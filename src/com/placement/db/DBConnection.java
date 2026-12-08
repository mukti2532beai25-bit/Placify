package com.placement.db;

import com.placement.exception.DataAccessException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DBConnection {

    private static final String URL = "jdbc:mysql://localhost:3306/placement_portal";
    private static final String USER = "root";
    private static final String PASSWORD = "dbms"; 

    public static Connection getConnection() throws DataAccessException {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
            return DriverManager.getConnection(URL, USER, PASSWORD);
        } catch (ClassNotFoundException e) {
            throw new DataAccessException("MySQL JDBC Driver not found.", e);
        } catch (SQLException e) {
            throw new DataAccessException("Database connection failed.", e);
        }
    }
}