
package com.rupix.service;

import com.rupix.database.DatabaseConnection;
import com.rupix.model.EscrowProject;
import com.rupix.escrow.EscrowStatus;
import com.rupix.exception.InvalidEscrowException;
import com.rupix.util.InputValidator;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class EscrowService {

    private static final String ESCROW_UPI = "escrow@rupix";

    private final List<EscrowProject> projects = new ArrayList<>();
    private final WalletService walletService;
    private final PaymentService paymentService;

    public EscrowService(WalletService walletService,
                         PaymentService paymentService) {

        if (walletService == null || paymentService == null)
            throw new IllegalArgumentException("Services cannot be null");

        this.walletService = walletService;
        this.paymentService = paymentService;

        if (walletService.getUser(ESCROW_UPI) == null)
            walletService.registerUser("RUPIX Escrow", ESCROW_UPI);

        loadProjects();
    }

    // Load projects from MySQL
    private void loadProjects() {

        String sql = "SELECT project_id, client_upi, freelancer_upi, " +
                "total_amount_paise, status FROM escrow_projects";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                EscrowProject p = new EscrowProject(
                        rs.getInt("project_id"),
                        rs.getString("client_upi"),
                        rs.getString("freelancer_upi"),
                        rs.getLong("total_amount_paise")
                );

                p.setStatus(EscrowStatus.valueOf(rs.getString("status")));
                projects.add(p);
            }

        } catch (SQLException e) {
            throw new RuntimeException("Could not load escrow projects.", e);
        }
    }

    // Save one project to MySQL
    private void saveProject(EscrowProject p) {

        String sql = "INSERT INTO escrow_projects " +
                "(project_id, client_upi, freelancer_upi, total_amount_paise, status) " +
                "VALUES (?, ?, ?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE status = VALUES(status)";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, p.getProjectId());
            ps.setString(2, p.getClientUpi());
            ps.setString(3, p.getFreelancerUpi());
            ps.setLong(4, p.getTotalAmountPaise());
            ps.setString(5, p.getStatus().name());

            ps.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException("Could not save escrow project.", e);
        }
    }

    public synchronized void createProject(EscrowProject project)
            throws InvalidEscrowException {

        if (project == null ||
                !InputValidator.isValidUpi(project.getClientUpi()) ||
                !InputValidator.isValidUpi(project.getFreelancerUpi()) ||
                !InputValidator.isValidAmount(project.getTotalAmountPaise()))
            throw new InvalidEscrowException("Invalid project details");

        if (project.getProjectId() <= 0)
            throw new InvalidEscrowException("Invalid project ID");

        if (ESCROW_UPI.equalsIgnoreCase(project.getClientUpi()) ||
                ESCROW_UPI.equalsIgnoreCase(project.getFreelancerUpi()))
            throw new InvalidEscrowException("Invalid project participant");

        for (EscrowProject old : projects) {
            if (old.getProjectId() == project.getProjectId())
                throw new InvalidEscrowException("Project ID already exists");
        }

        if (walletService.getUser(project.getClientUpi()) == null ||
                walletService.getUser(project.getFreelancerUpi()) == null)
            throw new InvalidEscrowException("User is not registered");

        projects.add(project);

        try {
            saveProject(project);
            System.out.println("Escrow project created successfully!");

        } catch (RuntimeException e) {
            projects.remove(project);

            throw new InvalidEscrowException(
                    "Unable to save project: " + e.getMessage());
        }
    }

    public synchronized void fundProject(int projectId)
            throws InvalidEscrowException {

        EscrowProject project = getProject(projectId);

        if (project.getStatus() != EscrowStatus.CREATED)
            throw new InvalidEscrowException("Project cannot be funded");

        try {
            paymentService.transfer(
                    project.getClientUpi(),
                    ESCROW_UPI,
                    project.getTotalAmountPaise()
            );

        } catch (RuntimeException e) {
            throw new InvalidEscrowException(
                    "Funding failed: " + e.getMessage());
        }

        project.setStatus(EscrowStatus.FUNDED);

        try {
            saveProject(project);
            System.out.println("Escrow project funded successfully!");

        } catch (RuntimeException e) {

            project.setStatus(EscrowStatus.CREATED);

            try {
                paymentService.transfer(
                        ESCROW_UPI,
                        project.getClientUpi(),
                        project.getTotalAmountPaise()
                );

            } catch (RuntimeException rollbackError) {

                throw new InvalidEscrowException(
                        "Project save failed and refund also failed: "
                                + rollbackError.getMessage());
            }

            throw new InvalidEscrowException(
                    "Project save failed. Funding was reversed.");
        }
    }

    public synchronized EscrowProject getProject(int projectId)
            throws InvalidEscrowException {

        for (EscrowProject p : projects) {
            if (p.getProjectId() == projectId)
                return p;
        }

        throw new InvalidEscrowException("Project not found");
    }

    public synchronized List<EscrowProject> getAllProjects() {
        return new ArrayList<>(projects);
    }

    public synchronized void saveProjectChanges() {

        for (EscrowProject project : projects) {
            saveProject(project);
        }
    }
}
