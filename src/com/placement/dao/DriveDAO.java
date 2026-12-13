
package com.placement.dao;

import com.placement.db.DBConnection;
import com.placement.enums.DriveStatus;
import com.placement.enums.DriveType;
import com.placement.exception.DataAccessException;
import com.placement.model.Company;
import com.placement.model.Drive;
import com.placement.model.EligibilityCriteria;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class DriveDAO {

    private static final int DEADLINE_HOUR = 17;

    // ------------------------------------------------------------
    // COMMON DRIVE SELECT
    // ------------------------------------------------------------

    private static final String DRIVE_SELECT =
            "SELECT d.DriveID, d.CompanyID, d.AdminID, "
            + "d.Role, d.PackageOffered, d.ApplicationDeadline, "
            + "d.NumberOfRounds, d.DriveType, d.DriveYear, "
            + "d.HiringCycle, d.Location, d.JoiningDate, d.Status, "
            + "c.Name AS CompanyName, "
            + "c.Industry AS CompanyIndustry, "
            + "c.Website AS CompanyWebsite, "
            + "c.HeadquartersLocation "
            + "FROM DRIVE d "
            + "JOIN COMPANY c ON d.CompanyID = c.CompanyID ";

    // ------------------------------------------------------------
    // COMPANY
    // ------------------------------------------------------------

    public int addCompany(Company company)
            throws DataAccessException {

        String sql =
                "INSERT INTO COMPANY "
                + "(Name, Industry, Website, HeadquartersLocation) "
                + "VALUES (?, ?, ?, ?)";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, company.getName());
            ps.setString(2, company.getIndustry());
            ps.setString(3, company.getWebsite());
            ps.setString(4, company.getHeadquartersLocation());

            ps.executeUpdate();

            int id = generatedId(ps);
            company.setCompanyId(id);

            return id;

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Could not add company: " + company.getName(), e);
        }
    }

    public Company getCompanyById(int companyId)
            throws DataAccessException {

        String sql =
                "SELECT CompanyID, Name, Industry, Website, "
                + "HeadquartersLocation "
                + "FROM COMPANY WHERE CompanyID = ?";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, companyId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapCompany(rs) : null;
            }

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Could not load company " + companyId, e);
        }
    }

    public List<Company> getAllCompanies()
            throws DataAccessException {

        String sql =
                "SELECT CompanyID, Name, Industry, Website, "
                + "HeadquartersLocation "
                + "FROM COMPANY ORDER BY CompanyID";

        List<Company> companies = new ArrayList<>();

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                companies.add(mapCompany(rs));
            }

            return companies;

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Could not load companies.", e);
        }
    }

    // ------------------------------------------------------------
    // INSERT DRIVE AND ELIGIBILITY
    // ------------------------------------------------------------

    public int addDrive(
            Drive drive,
            List<EligibilityCriteria> criteria)
            throws DataAccessException {

        String driveSql =
                "INSERT INTO DRIVE "
                + "(CompanyID, AdminID, Role, PackageOffered, "
                + "ApplicationDeadline, NumberOfRounds, DriveType, "
                + "DriveYear, HiringCycle, Location, JoiningDate, Status) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        String eligibilitySql =
                "INSERT INTO ELIGIBILITY_CRITERIA "
                + "(DriveID, BranchID, MinCGPA, MaxBacklogs) "
                + "VALUES (?, ?, ?, ?)";

        Connection con = null;

        try {
            con = DBConnection.getConnection();
            con.setAutoCommit(false);

            int driveId;

            try (PreparedStatement ps = con.prepareStatement(
                    driveSql, Statement.RETURN_GENERATED_KEYS)) {

                ps.setInt(1, drive.getCompany().getCompanyId());
                ps.setInt(2, drive.getAdminId());
                ps.setString(3, drive.getRole());
                ps.setDouble(4, drive.getPackageOffered());

                ps.setTimestamp(
                        5,
                        Timestamp.valueOf(
                                drive.getApplicationDeadline()
                                        .atTime(DEADLINE_HOUR, 0)));

                ps.setInt(6, drive.getNumberOfRounds());
                ps.setString(7, toDbType(drive.getDriveType()));

                int year = drive.getDriveYear() > 0
                        ? drive.getDriveYear()
                        : LocalDate.now().getYear();

                ps.setInt(8, year);

                String hiringCycle = drive.getHiringCycle();

                ps.setString(
                        9,
                        hiringCycle == null || hiringCycle.isBlank()
                                ? "Main"
                                : hiringCycle);

                ps.setString(10, drive.getLocation());

                if (drive.getJoiningDate() == null) {
                    ps.setNull(11, java.sql.Types.DATE);
                } else {
                    ps.setDate(
                            11,
                            java.sql.Date.valueOf(drive.getJoiningDate()));
                }

                ps.setString(12, toDbStatus(drive.getDriveStatus()));

                ps.executeUpdate();

                driveId = generatedId(ps);
            }

            if (criteria != null && !criteria.isEmpty()) {

                try (PreparedStatement ps =
                             con.prepareStatement(eligibilitySql)) {

                    for (EligibilityCriteria ec : criteria) {

                        ps.setInt(1, driveId);
                        ps.setInt(2, ec.getBranchId());
                        ps.setDouble(3, ec.getMinCGPA());
                        ps.setInt(4, ec.getMaxBacklogs());

                        ps.addBatch();
                    }

                    ps.executeBatch();
                }
            }

            con.commit();

            drive.setDriveId(driveId);

            return driveId;

        } catch (SQLException e) {

            rollbackQuietly(con);

            throw new DataAccessException(
                    "Could not add drive: " + drive.getRole(), e);

        } finally {
            closeQuietly(con);
        }
    }

    // ------------------------------------------------------------
    // DRIVE RETRIEVAL
    // ------------------------------------------------------------

    public Drive getDriveById(int driveId)
            throws DataAccessException {

        return queryOne(
                DRIVE_SELECT + "WHERE d.DriveID = ?",
                driveId);
    }

    public Optional<Drive> findDriveById(int driveId)
            throws DataAccessException {

        return Optional.ofNullable(getDriveById(driveId));
    }

    public List<Drive> getAllDrives()
            throws DataAccessException {

        return queryDrives(
                DRIVE_SELECT
                + "ORDER BY d.ApplicationDeadline, d.DriveID");
    }

    public List<Drive> findAllByPackageDesc()
            throws DataAccessException {

        return queryDrives(
                DRIVE_SELECT
                + "ORDER BY d.PackageOffered DESC, d.DriveID");
    }

    public List<Drive> getDrivesByStatus(DriveStatus status)
            throws DataAccessException {

        return queryDrives(
                DRIVE_SELECT
                + "WHERE d.Status = ? "
                + "ORDER BY d.ApplicationDeadline, d.DriveID",
                toDbStatus(status));
    }

    // ------------------------------------------------------------
    // ELIGIBLE DRIVES
    // ------------------------------------------------------------

    public List<Drive> getEligibleDrives(
            int branchId,
            double cgpa,
            int backlogs)
            throws DataAccessException {

        String sql =
                DRIVE_SELECT
                + "JOIN ELIGIBILITY_CRITERIA e "
                + "ON e.DriveID = d.DriveID "
                + "WHERE e.BranchID = ? "
                + "AND e.MinCGPA <= ? "
                + "AND e.MaxBacklogs >= ? "
                + "AND d.Status = 'Upcoming' "
                + "AND DATE(d.ApplicationDeadline) >= CURDATE() "
                + "ORDER BY d.ApplicationDeadline, d.DriveID";

        return queryDrives(sql, branchId, cgpa, backlogs);
    }

    // ------------------------------------------------------------
    // UPDATE DRIVE STATUS
    // ------------------------------------------------------------

    public void updateDriveStatus(
            int driveId,
            DriveStatus status)
            throws DataAccessException {

        String sql =
                "UPDATE DRIVE SET Status = ? WHERE DriveID = ?";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, toDbStatus(status));
            ps.setInt(2, driveId);

            if (ps.executeUpdate() == 0) {
                throw new DataAccessException(
                        "Drive not found: " + driveId);
            }

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Could not update drive status.", e);
        }
    }

    // ------------------------------------------------------------
    // ELIGIBILITY CRITERIA
    // ------------------------------------------------------------

    public List<EligibilityCriteria> getEligibilityForDrive(int driveId)
            throws DataAccessException {

        String sql =
                "SELECT DriveID, BranchID, MinCGPA, MaxBacklogs "
                + "FROM ELIGIBILITY_CRITERIA "
                + "WHERE DriveID = ? ORDER BY BranchID";

        List<EligibilityCriteria> list = new ArrayList<>();

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, driveId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    list.add(new EligibilityCriteria(
                            rs.getInt("DriveID"),
                            rs.getInt("BranchID"),
                            rs.getDouble("MinCGPA"),
                            rs.getInt("MaxBacklogs")));
                }
            }

            return list;

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Could not load eligibility for drive "
                    + driveId, e);
        }
    }

    public void saveEligibility(EligibilityCriteria ec)
            throws DataAccessException {

        String sql =
                "INSERT INTO ELIGIBILITY_CRITERIA "
                + "(DriveID, BranchID, MinCGPA, MaxBacklogs) "
                + "VALUES (?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE "
                + "MinCGPA = VALUES(MinCGPA), "
                + "MaxBacklogs = VALUES(MaxBacklogs)";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, ec.getDriveId());
            ps.setInt(2, ec.getBranchId());
            ps.setDouble(3, ec.getMinCGPA());
            ps.setInt(4, ec.getMaxBacklogs());

            ps.executeUpdate();

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Could not save eligibility.", e);
        }
    }

    // ------------------------------------------------------------
    // QUERY HELPERS
    // ------------------------------------------------------------

    private Drive queryOne(String sql, Object... params)
            throws DataAccessException {

        List<Drive> list = queryDrives(sql, params);

        return list.isEmpty() ? null : list.get(0);
    }

    private List<Drive> queryDrives(
            String sql,
            Object... params)
            throws DataAccessException {

        List<Drive> drives = new ArrayList<>();

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    drives.add(mapDrive(rs));
                }
            }

            return drives;

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Could not load drives.", e);
        }
    }

    // ------------------------------------------------------------
    // RESULT SET MAPPING
    // ------------------------------------------------------------

    private Company mapCompany(ResultSet rs)
            throws SQLException {

        return new Company(
                rs.getInt("CompanyID"),
                rs.getString("Name"),
                rs.getString("Industry"),
                rs.getString("Website"),
                rs.getString("HeadquartersLocation"));
    }

    private Drive mapDrive(ResultSet rs)
            throws SQLException {

        Timestamp deadlineTimestamp =
                rs.getTimestamp("ApplicationDeadline");

        LocalDate deadline =
                deadlineTimestamp.toLocalDateTime().toLocalDate();

        java.sql.Date joiningSqlDate =
                rs.getDate("JoiningDate");

        LocalDate joiningDate =
                joiningSqlDate == null
                        ? null
                        : joiningSqlDate.toLocalDate();

        return new Drive(
                rs.getInt("DriveID"),
                mapCompany(rs),
                rs.getInt("AdminID"),
                rs.getString("Role"),
                rs.getDouble("PackageOffered"),
                null,
                deadline,
                joiningDate,
                rs.getInt("NumberOfRounds"),
                fromDbStatus(rs.getString("Status")),
                fromDbType(rs.getString("DriveType")),
                rs.getInt("DriveYear"),
                rs.getString("HiringCycle"),
                rs.getString("Location"));
    }

    // ------------------------------------------------------------
    // ENUM CONVERSION
    // ------------------------------------------------------------

    private static String toDbStatus(DriveStatus status) {

        switch (status) {

            case UPCOMING:
                return "Upcoming";

            case ONGOING:
                return "Ongoing";

            case CLOSED:
                return "Closed";

            default:
                throw new IllegalArgumentException(
                        "Unknown drive status: " + status);
        }
    }

    private static DriveStatus fromDbStatus(String status) {

        switch (status.trim().toLowerCase()) {

            case "upcoming":
                return DriveStatus.UPCOMING;

            case "ongoing":
                return DriveStatus.ONGOING;

            case "closed":
                return DriveStatus.CLOSED;

            default:
                throw new IllegalArgumentException(
                        "Unknown database drive status: " + status);
        }
    }

    private static String toDbType(DriveType type) {

        return type == DriveType.INTERNSHIP
                ? "Internship"
                : "Full-time";
    }

    private static DriveType fromDbType(String type) {

        return "Internship".equalsIgnoreCase(type)
                ? DriveType.INTERNSHIP
                : DriveType.FULL_TIME;
    }

    // ------------------------------------------------------------
    // DATABASE HELPERS
    // ------------------------------------------------------------

    private int generatedId(PreparedStatement ps)
            throws SQLException {

        try (ResultSet keys = ps.getGeneratedKeys()) {

            if (keys.next()) {
                return keys.getInt(1);
            }

            throw new SQLException(
                    "No generated key returned.");
        }
    }

    private void rollbackQuietly(Connection con) {

        if (con != null) {
            try {
                con.rollback();
            } catch (SQLException ignored) {
                // Rollback failure ignored.
            }
        }
    }

    private void closeQuietly(Connection con) {

        if (con != null) {
            try {
                con.setAutoCommit(true);
                con.close();
            } catch (SQLException ignored) {
                // Close failure ignored.
            }
        }
    }
}
