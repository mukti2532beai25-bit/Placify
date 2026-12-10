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

/**
 * Member 2 - DAO for the COMPANY, DRIVE and ELIGIBILITY_CRITERIA tables (database/schema.sql).
 * Java enums are UPPER_CASE while the database stores 'Upcoming', 'Full-time' etc.,
 * so toDbStatus/toDbType and fromDb... convert both ways.
 */
public class DriveDAO {

    /** Hour of day used for the DATETIME deadline column (matches the seed data: 17:00). */
    private static final int DEADLINE_HOUR = 17;

    private static final String DRIVE_SELECT =
        "SELECT d.DriveID, d.AdminID, d.Role, d.PackageOffered, d.ApplicationDeadline, "
      + "d.NumberOfRounds, d.DriveType, d.Status, "
      + "c.CompanyID, c.Name, c.Industry, c.Website, c.HeadquartersLocation "
      + "FROM DRIVE d JOIN COMPANY c ON d.CompanyID = c.CompanyID ";

    // ---------------------------------------------------------------- COMPANY

    /** Inserts a company, sets the generated id on the object and returns it. */
    public int addCompany(Company c) throws DataAccessException {
        String sql = "INSERT INTO COMPANY (Name, Industry, Website, HeadquartersLocation) VALUES (?,?,?,?)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, c.getName());
            ps.setString(2, c.getIndustry());
            ps.setString(3, c.getWebsite());
            ps.setString(4, c.getHeadquartersLocation());
            ps.executeUpdate();
            int id = generatedId(ps);
            c.setCompanyId(id);
            return id;
        } catch (SQLException e) {
            throw new DataAccessException("Could not add company: " + c.getName(), e);
        }
    }

    /** Returns the company, or null if there is no such id (caller throws RecordNotFoundException). */
    public Company getCompanyById(int companyId) throws DataAccessException {
        String sql = "SELECT * FROM COMPANY WHERE CompanyID = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, companyId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapCompany(rs) : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load company " + companyId, e);
        }
    }

    public List<Company> getAllCompanies() throws DataAccessException {
        String sql = "SELECT * FROM COMPANY ORDER BY CompanyID";
        List<Company> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapCompany(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Could not load companies.", e);
        }
    }

    // ------------------------------------------------------------------ DRIVE

    /**
     * Inserts a drive and its eligibility rules in ONE transaction (all or nothing).
     * Sets the generated id on the Drive and returns it. DriveYear is taken from the deadline year.
     */
    public int addDrive(Drive d, List<EligibilityCriteria> criteria) throws DataAccessException {
        String driveSql = "INSERT INTO DRIVE (CompanyID, AdminID, Role, PackageOffered, ApplicationDeadline, "
                        + "NumberOfRounds, DriveType, DriveYear, Status) VALUES (?,?,?,?,?,?,?,?,?)";
        String eligSql  = "INSERT INTO ELIGIBILITY_CRITERIA (DriveID, BranchID, MinCGPA, MaxBacklogs) "
                        + "VALUES (?,?,?,?)";
        Connection con = null;
        try {
            con = DBConnection.getConnection();
            con.setAutoCommit(false);

            int driveId;
            try (PreparedStatement ps = con.prepareStatement(driveSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, d.getCompany().getCompanyId());
                ps.setInt(2, d.getAdminId());
                ps.setString(3, d.getRole());
                ps.setDouble(4, d.getPackageOffered());
                ps.setTimestamp(5, Timestamp.valueOf(d.getApplicationDeadline().atTime(DEADLINE_HOUR, 0)));
                ps.setInt(6, d.getNumberOfRounds());
                ps.setString(7, toDbType(d.getDriveType()));
                ps.setInt(8, d.getApplicationDeadline().getYear());
                ps.setString(9, toDbStatus(d.getDriveStatus()));
                ps.executeUpdate();
                driveId = generatedId(ps);
            }

            if (criteria != null && !criteria.isEmpty()) {
                try (PreparedStatement ps = con.prepareStatement(eligSql)) {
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
            d.setDriveId(driveId);
            return driveId;
        } catch (SQLException e) {
            rollbackQuietly(con);
            throw new DataAccessException("Could not add drive: " + d.getRole(), e);
        } finally {
            closeQuietly(con);
        }
    }

    /** Returns the drive with its company, or null if not found. */
    public Drive getDriveById(int driveId) throws DataAccessException {
        return queryOne(DRIVE_SELECT + "WHERE d.DriveID = ?", driveId);
    }

    /** Same as getDriveById but wrapped in Optional (used by ApplicationDAO). */
    public Optional<Drive> findDriveById(int id) throws DataAccessException {
        return Optional.ofNullable(getDriveById(id));
    }

    public List<Drive> getAllDrives() throws DataAccessException {
        return queryDrives(DRIVE_SELECT + "ORDER BY d.ApplicationDeadline, d.DriveID");
    }

    /** Drives ranked by package, highest first (same order as PackageComparator). */
    public List<Drive> findAllByPackageDesc() throws DataAccessException {
        return queryDrives(DRIVE_SELECT + "ORDER BY d.PackageOffered DESC, d.DriveID");
    }

    public List<Drive> getDrivesByStatus(DriveStatus status) throws DataAccessException {
        return queryDrives(DRIVE_SELECT + "WHERE d.Status = ? ORDER BY d.ApplicationDeadline, d.DriveID",
                           toDbStatus(status));
    }

    /**
     * Drives a student can apply to, same rule as DriveService.getEligibleDrives():
     * branch has a rule, CGPA and backlogs within limits, status Upcoming, deadline not passed.
     */
    public List<Drive> getEligibleDrives(int branchId, double cgpa, int backlogs)
            throws DataAccessException {
        String sql = DRIVE_SELECT
            + "JOIN ELIGIBILITY_CRITERIA e ON e.DriveID = d.DriveID "
            + "WHERE e.BranchID = ? AND e.MinCGPA <= ? AND e.MaxBacklogs >= ? "
            + "AND d.Status = 'Upcoming' AND DATE(d.ApplicationDeadline) >= CURDATE() "
            + "ORDER BY d.ApplicationDeadline, d.DriveID";
        return queryDrives(sql, branchId, cgpa, backlogs);
    }

    public void updateDriveStatus(int driveId, DriveStatus status) throws DataAccessException {
        String sql = "UPDATE DRIVE SET Status = ? WHERE DriveID = ?";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, toDbStatus(status));
            ps.setInt(2, driveId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not update status of drive " + driveId, e);
        }
    }

    // ------------------------------------------------------ ELIGIBILITY_CRITERIA

    public List<EligibilityCriteria> getEligibilityForDrive(int driveId) throws DataAccessException {
        String sql = "SELECT DriveID, BranchID, MinCGPA, MaxBacklogs FROM ELIGIBILITY_CRITERIA "
                   + "WHERE DriveID = ? ORDER BY BranchID";
        List<EligibilityCriteria> list = new ArrayList<>();
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, driveId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new EligibilityCriteria(rs.getInt("DriveID"), rs.getInt("BranchID"),
                             rs.getDouble("MinCGPA"), rs.getInt("MaxBacklogs")));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("Could not load eligibility for drive " + driveId, e);
        }
    }

    /** Adds a rule, or updates it if that branch already has one for the drive (like DriveService.addEligibility). */
    public void saveEligibility(EligibilityCriteria ec) throws DataAccessException {
        String sql = "INSERT INTO ELIGIBILITY_CRITERIA (DriveID, BranchID, MinCGPA, MaxBacklogs) VALUES (?,?,?,?) "
                   + "ON DUPLICATE KEY UPDATE MinCGPA = VALUES(MinCGPA), MaxBacklogs = VALUES(MaxBacklogs)";
        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, ec.getDriveId());
            ps.setInt(2, ec.getBranchId());
            ps.setDouble(3, ec.getMinCGPA());
            ps.setInt(4, ec.getMaxBacklogs());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Could not save eligibility for drive " + ec.getDriveId(), e);
        }
    }

    // ---------------------------------------------------------------- helpers

    private Drive queryOne(String sql, Object... params) throws DataAccessException {
        List<Drive> list = queryDrives(sql, params);
        return list.isEmpty() ? null : list.get(0);
    }

    /** Runs a drive query with positional parameters (String / int / double). */
    private List<Drive> queryDrives(String sql, Object... params) throws DataAccessException {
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
            throw new DataAccessException("Could not load drives.", e);
        }
    }

    private Company mapCompany(ResultSet rs) throws SQLException {
        return new Company(rs.getInt("CompanyID"), rs.getString("Name"),
                           rs.getString("Industry"), rs.getString("Website"),
                           rs.getString("HeadquartersLocation"));
    }

    private Drive mapDrive(ResultSet rs) throws SQLException {
        LocalDate deadline = rs.getTimestamp("ApplicationDeadline").toLocalDateTime().toLocalDate();
        return new Drive(rs.getInt("DriveID"), mapCompany(rs), rs.getInt("AdminID"),
                         rs.getString("Role"), rs.getDouble("PackageOffered"), deadline,
                         rs.getInt("NumberOfRounds"), fromDbStatus(rs.getString("Status")),
                         fromDbType(rs.getString("DriveType")));
    }

    // Java enum <-> database text ('UPCOMING' <-> 'Upcoming', 'FULL_TIME' <-> 'Full-time')

    private static String toDbStatus(DriveStatus s) {
        String n = s.name();
        return n.charAt(0) + n.substring(1).toLowerCase();
    }

    private static DriveStatus fromDbStatus(String s) {
        return DriveStatus.valueOf(s.toUpperCase());
    }

    private static String toDbType(DriveType t) {
        return (t == DriveType.INTERNSHIP) ? "Internship" : "Full-time";
    }

    private static DriveType fromDbType(String s) {
        return "Internship".equalsIgnoreCase(s) ? DriveType.INTERNSHIP : DriveType.FULL_TIME;
    }

    private int generatedId(PreparedStatement ps) throws SQLException {
        try (ResultSet keys = ps.getGeneratedKeys()) {
            if (keys.next()) return keys.getInt(1);
            throw new SQLException("No generated key returned.");
        }
    }

    private void rollbackQuietly(Connection con) {
        if (con != null) { try { con.rollback(); } catch (SQLException ignored) { } }
    }

    private void closeQuietly(Connection con) {
        if (con != null) { try { con.setAutoCommit(true); con.close(); } catch (SQLException ignored) { } }
    }
}