
package com.rupix.service;

import com.rupix.database.DatabaseConnection;
import com.rupix.model.Milestone;
import com.rupix.model.EscrowProject;
import com.rupix.escrow.EscrowStatus;
import com.rupix.exception.InvalidEscrowException;
import com.rupix.util.InputValidator;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MilestoneService {

    private static final String ESCROW_UPI = "escrow@rupix";

    private final List<Milestone> milestones = new ArrayList<>();
    private final EscrowService escrowService;
    private final PaymentService paymentService;

    public MilestoneService(EscrowService escrowService,
                            PaymentService paymentService) {

        if (escrowService == null || paymentService == null)
            throw new IllegalArgumentException("Services cannot be null");

        this.escrowService = escrowService;
        this.paymentService = paymentService;
        loadMilestones();
    }

    // Load milestones from MySQL
    private void loadMilestones() {

        String sql = "SELECT milestone_id, project_id, description, " +
                "amount_paise, status FROM milestones";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                Milestone m = new Milestone(
                        rs.getInt("milestone_id"),
                        rs.getInt("project_id"),
                        rs.getString("description"),
                        rs.getLong("amount_paise")
                );

                m.setStatus(EscrowStatus.valueOf(rs.getString("status")));
                milestones.add(m);
            }

        } catch (SQLException e) {
            throw new RuntimeException("Could not load milestones.", e);
        }
    }

    // Save one milestone to MySQL
    private void saveMilestone(Milestone m) {

        String sql = "INSERT INTO milestones " +
                "(milestone_id, project_id, description, amount_paise, status) " +
                "VALUES (?, ?, ?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE status = VALUES(status)";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, m.getMilestoneId());
            ps.setInt(2, m.getProjectId());
            ps.setString(3, m.getDescription());
            ps.setLong(4, m.getAmountPaise());
            ps.setString(5, m.getStatus().name());
            ps.executeUpdate();

        } catch (SQLException e) {
            throw new RuntimeException("Could not save milestone.", e);
        }
    }

    // Add a new milestone
    public synchronized void addMilestone(Milestone m, EscrowProject p)
            throws InvalidEscrowException {

        if (m == null || p == null ||
                (p.getStatus() != EscrowStatus.FUNDED &&
                        p.getStatus() != EscrowStatus.IN_PROGRESS))
            throw new InvalidEscrowException("Invalid project or milestone");

        if (m.getMilestoneId() <= 0 ||
                m.getProjectId() != p.getProjectId() ||
                !InputValidator.isValidAmount(m.getAmountPaise()) ||
                !InputValidator.isValidDescription(m.getDescription()))
            throw new InvalidEscrowException("Invalid milestone details");

        long total = m.getAmountPaise();

        for (Milestone old : milestones) {
            if (old.getMilestoneId() == m.getMilestoneId())
                throw new InvalidEscrowException("Duplicate milestone ID");

            if (old.getProjectId() == p.getProjectId()) {
                try {
                    total = Math.addExact(total, old.getAmountPaise());
                } catch (ArithmeticException e) {
                    throw new InvalidEscrowException("Milestone amount overflow");
                }
            }
        }

        if (total > p.getTotalAmountPaise())
            throw new InvalidEscrowException("Milestone budget exceeded");

        EscrowStatus oldStatus = p.getStatus();
        milestones.add(m);
        p.setStatus(EscrowStatus.IN_PROGRESS);

        try {
            saveMilestone(m);
            escrowService.saveProjectChanges();
            System.out.println("Milestone added successfully!");

        } catch (RuntimeException e) {
            milestones.remove(m);
            p.setStatus(oldStatus);
            throw new InvalidEscrowException("Could not save milestone: " + e.getMessage());
        }
    }

    // Approve milestone
    public synchronized void approveMilestone(int id)
            throws InvalidEscrowException {

        Milestone m = getMilestone(id);

        if (m.getStatus() != EscrowStatus.PENDING)
            throw new InvalidEscrowException("Milestone cannot be approved");

        m.setStatus(EscrowStatus.APPROVED);

        try {
            saveMilestone(m);
            System.out.println("Milestone approved successfully!");

        } catch (RuntimeException e) {
            m.setStatus(EscrowStatus.PENDING);
            throw new InvalidEscrowException("Approval failed: " + e.getMessage());
        }
    }

    // Release milestone payment
    public synchronized void releaseMilestone(int id)
            throws InvalidEscrowException {

        Milestone m = getMilestone(id);

        if (m.getStatus() != EscrowStatus.APPROVED)
            throw new InvalidEscrowException("Milestone must be approved first");

        EscrowProject p = escrowService.getProject(m.getProjectId());

        if (p.getStatus() != EscrowStatus.IN_PROGRESS)
            throw new InvalidEscrowException("Project is not in progress");

        paymentService.transfer(ESCROW_UPI, p.getFreelancerUpi(),
                m.getAmountPaise());

        m.setStatus(EscrowStatus.RELEASED);

        boolean completed = true;
        for (Milestone item : milestones) {
            if (item.getProjectId() == p.getProjectId() &&
                    item.getStatus() != EscrowStatus.RELEASED) {
                completed = false;
                break;
            }
        }

        if (completed)
            p.setStatus(EscrowStatus.COMPLETED);

        try {
            saveMilestone(m);
            escrowService.saveProjectChanges();
            System.out.println("Milestone released successfully!");

        } catch (RuntimeException e) {
            throw new InvalidEscrowException(
                    "Payment transferred but saving failed. Check database: "
                            + e.getMessage());
        }
    }

    // Find milestone by ID
    public synchronized Milestone getMilestone(int id)
            throws InvalidEscrowException {

        for (Milestone m : milestones) {
            if (m.getMilestoneId() == id)
                return m;
        }

        throw new InvalidEscrowException("Milestone not found");
    }

    // Get all milestones of a project
    public synchronized List<Milestone> getMilestonesByProject(int id) {

        List<Milestone> result = new ArrayList<>();

        for (Milestone m : milestones) {
            if (m.getProjectId() == id)
                result.add(m);
        }

        return result;
    }
}
