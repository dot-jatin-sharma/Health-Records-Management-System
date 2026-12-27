package com.hrms;

import com.hrms.dao.AllergyDao;
import com.hrms.dao.AuditDao;
import com.hrms.dao.ConditionDao;
import com.hrms.dao.ConsentDao;
import com.hrms.dao.DiagnosisDao;
import com.hrms.dao.DoctorDao;
import com.hrms.dao.LabDao;
import com.hrms.dao.NoteDao;
import com.hrms.dao.PatientDao;
import com.hrms.dao.PrescriptionDao;
import com.hrms.dao.SummaryDao;
import com.hrms.dao.UserDao;
import com.hrms.dao.VaccinationDao;
import com.hrms.dao.VisitDao;
import com.hrms.dao.jdbc.JdbcAllergyDao;
import com.hrms.dao.jdbc.JdbcAuditDao;
import com.hrms.dao.jdbc.JdbcConditionDao;
import com.hrms.dao.jdbc.JdbcConsentDao;
import com.hrms.dao.jdbc.JdbcDiagnosisDao;
import com.hrms.dao.jdbc.JdbcDoctorDao;
import com.hrms.dao.jdbc.JdbcLabDao;
import com.hrms.dao.jdbc.JdbcNoteDao;
import com.hrms.dao.jdbc.JdbcPatientDao;
import com.hrms.dao.jdbc.JdbcPrescriptionDao;
import com.hrms.dao.jdbc.JdbcSummaryDao;
import com.hrms.dao.jdbc.JdbcUserDao;
import com.hrms.dao.jdbc.JdbcVaccinationDao;
import com.hrms.dao.jdbc.JdbcVisitDao;
import com.hrms.model.DoctorSummary;
import com.hrms.model.HistoryRow;
import com.hrms.model.PatientSummary;
import com.hrms.model.RecordType;
import com.hrms.service.AccessPolicy;
import com.hrms.service.AuditService;
import com.hrms.service.AuthService;
import com.hrms.service.ClinicalService;
import com.hrms.service.ConsentService;
import com.hrms.service.PatientService;
import com.hrms.service.SummaryService;
import com.hrms.service.UserService;
import com.hrms.ui.AdminMenu;
import com.hrms.ui.AuthMenu;
import com.hrms.ui.ConsoleIO;
import com.hrms.ui.DoctorMenu;
import com.hrms.ui.Pager;
import com.hrms.ui.PatientMenu;
import com.hrms.ui.PatientWorkspaceMenu;
import com.hrms.ui.SummaryPrinter;
import com.hrms.util.AppLogger;
import com.hrms.util.Database;
import com.hrms.util.DateUtil;
import com.hrms.util.Session;
import com.hrms.util.Tx;
import java.time.LocalDate;
import java.util.List;
import java.util.logging.Logger;

/**
 * Application entry point (Section 1, Section 8.1, Section 10.2).
 */
public class Main {

    private static final Logger LOG = Logger.getLogger(Main.class.getName());

    public static void main(String[] args) {
        AppLogger.init();
        LOG.info("HRMS starting up");

        try {
            Database.loadConfig();
        } catch (Exception e) {
            System.err.println("Cannot connect to database. Check db.properties.");
            System.exit(1);
            return;
        }

        if (!Database.testConnection()) {
            System.err.println("Cannot connect to database. Check db.properties.");
            System.exit(1);
            return;
        }

        UserDao userDao = new JdbcUserDao();
        PatientDao patientDao = new JdbcPatientDao();
        DoctorDao doctorDao = new JdbcDoctorDao();
        ConsentDao consentDao = new JdbcConsentDao();
        AuditDao auditDao = new JdbcAuditDao();
        VisitDao visitDao = new JdbcVisitDao();
        DiagnosisDao diagnosisDao = new JdbcDiagnosisDao();
        PrescriptionDao prescriptionDao = new JdbcPrescriptionDao();
        AllergyDao allergyDao = new JdbcAllergyDao();
        ConditionDao conditionDao = new JdbcConditionDao();
        LabDao labDao = new JdbcLabDao();
        VaccinationDao vaccinationDao = new JdbcVaccinationDao();
        NoteDao noteDao = new JdbcNoteDao();
        SummaryDao summaryDao = new JdbcSummaryDao();

        AuditService auditService = new AuditService(auditDao, patientDao);
        AccessPolicy accessPolicy = new AccessPolicy(consentDao, doctorDao, auditService);
        AuthService authService = new AuthService(userDao, patientDao, doctorDao, auditService, Tx::run);
        UserService userService = new UserService(
                userDao, doctorDao, patientDao, auditService, accessPolicy, Tx::run);
        PatientService patientService = new PatientService(
                patientDao, doctorDao, userDao, auditService, accessPolicy, Tx::run);
        ConsentService consentService = new ConsentService(
                consentDao, doctorDao, patientDao, userDao, auditService, accessPolicy, Tx::run);
        ClinicalService clinicalService = new ClinicalService(
                visitDao, diagnosisDao, prescriptionDao, allergyDao, conditionDao,
                labDao, vaccinationDao, noteDao, doctorDao, auditService, accessPolicy, Tx::run);
        SummaryService summaryService = new SummaryService(
                summaryDao, patientDao, doctorDao, auditService, accessPolicy);

        ConsoleIO io = new ConsoleIO();
        AdminMenu adminMenu = new AdminMenu(io, userService, auditService, authService);
        PatientMenu patientMenu = new PatientMenu(io, patientService, consentService, auditService, authService);
        wirePatientSummary(io, patientMenu, summaryService);

        PatientWorkspaceMenu workspaceMenu = new PatientWorkspaceMenu(io, clinicalService);
        wireWorkspaceSummary(io, workspaceMenu, summaryService);

        DoctorMenu doctorMenu = new DoctorMenu(
                io, patientService, consentService, accessPolicy, authService, workspaceMenu);
        AuthMenu authMenu = new AuthMenu(io, authService, adminMenu);
        authMenu.setDoctorMenuHandler(doctorMenu::show);
        authMenu.setPatientMenuHandler(patientMenu::show);
        authMenu.start();

        LOG.info("HRMS shutting down");
    }

    private static void wirePatientSummary(ConsoleIO io, PatientMenu menu, SummaryService summaryService) {
        menu.setSummaryHandlers(
                () -> {
                    PatientSummary s = summaryService.patientOwnSummary(
                            Session.currentUser(), Session.currentPatientId());
                    SummaryPrinter.printFullSummary(io, s, true);
                },
                () -> {
                    PatientSummary s = summaryService.patientOwnSummary(
                            Session.currentUser(), Session.currentPatientId());
                    io.printHeader("VISITS & PRESCRIPTIONS");
                    SummaryPrinter.printRecentVisits(io, s.getRecentVisits());
                    SummaryPrinter.printCurrentMedications(io, s.getCurrentMedications());
                    SummaryPrinter.printSharedNotes(io, s.getSharedNotes());
                },
                () -> {
                    PatientSummary s = summaryService.patientOwnSummary(
                            Session.currentUser(), Session.currentPatientId());
                    io.printHeader("LABS & VACCINATIONS");
                    SummaryPrinter.printRecentLabs(io, s.getRecentLabs());
                    SummaryPrinter.printVaccinations(io, s.getVaccinations());
                },
                () -> {
                    PatientSummary s = summaryService.patientOwnSummary(
                            Session.currentUser(), Session.currentPatientId());
                    io.printHeader("ALLERGIES & CONDITIONS");
                    SummaryPrinter.printAllergiesAndConditions(io, s);
                }
        );
    }

    private static void wireWorkspaceSummary(ConsoleIO io, PatientWorkspaceMenu menu, SummaryService summaryService) {
        menu.setSummaryHandlers(
                (patient, treatingDoctorId) -> {
                    PatientSummary s = summaryService.fullSummary(
                            Session.currentUser(), Session.currentDoctorId(),
                            patient.getPatientId(), treatingDoctorId);
                    SummaryPrinter.printFullSummary(io, s, false);
                },
                (patient, treatingDoctorId) -> {
                    io.printHeader("FULL HISTORY");
                    io.println("Type: 1. ALL | 2. VISIT | 3. DIAGNOSIS | 4. PRESCRIPTION | "
                            + "5. ALLERGY | 6. CONDITION | 7. LAB | 8. VACCINATION | 9. NOTE");
                    int t = io.readChoice("Choice: ", 1, 9);
                    RecordType type = RecordType.values()[t - 1];
                    LocalDate from = io.readDate("From Date", false, true);
                    LocalDate to = io.readDate("To Date", false, true);
                    if ((from != null || to != null) && (type == RecordType.ALL || type == RecordType.ALLERGY)) {
                        io.println("Note: Allergies do not have a recorded date and are omitted when a date filter is applied.");
                    }
                    String[] headers = {"Type", "ID", "Date", "Summary"};
                    Pager.browse(io, "FULL HISTORY", headers,
                            page -> summaryService.history(
                                    Session.currentUser(), Session.currentDoctorId(),
                                    patient.getPatientId(), treatingDoctorId, type, from, to, page),
                            r -> new String[]{
                                    r.getRecordType().name(),
                                    String.valueOf(r.getEntityId()),
                                    r.getRecordDate() != null ? DateUtil.formatDate(r.getRecordDate()) : "-",
                                    r.getSummary()
                            });
                    if (io.confirm("Edit one of your own entries?")) {
                        menu.editOwnEntry(Session.currentDoctorId());
                    }
                },
                patientId -> {
                    List<DoctorSummary> doctors = summaryService.listTreatingDoctors(
                            Session.currentUser(), Session.currentDoctorId(), patientId);
                    if (doctors.isEmpty()) {
                        io.println("No records yet for this patient.");
                        return Session.currentDoctorId();
                    }
                    io.printHeader("Step 1 - Select a treating doctor");
                    for (int i = 0; i < doctors.size(); i++) {
                        DoctorSummary d = doctors.get(i);
                        String last = d.getLastVisit() != null ? ", last " + DateUtil.formatDate(d.getLastVisit()) : "";
                        io.println("  " + (i + 1) + ". " + d.getFullName() + " (" + d.getSpecialization() + ")   "
                                + d.getVisitCount() + " visits" + last);
                    }
                    io.println("  0. Back");
                    int choice = io.readChoice("Choice: ", 0, doctors.size());
                    return choice == 0 ? null : doctors.get(choice - 1).getDoctorId();
                }
        );
    }
}
