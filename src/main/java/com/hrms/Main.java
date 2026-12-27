package com.hrms;

import com.hrms.dao.AuditDao;
import com.hrms.dao.ConsentDao;
import com.hrms.dao.DoctorDao;
import com.hrms.dao.PatientDao;
import com.hrms.dao.UserDao;
import com.hrms.dao.jdbc.JdbcAuditDao;
import com.hrms.dao.jdbc.JdbcConsentDao;
import com.hrms.dao.jdbc.JdbcDoctorDao;
import com.hrms.dao.jdbc.JdbcPatientDao;
import com.hrms.dao.jdbc.JdbcUserDao;
import com.hrms.service.AccessPolicy;
import com.hrms.service.AuditService;
import com.hrms.service.AuthService;
import com.hrms.service.ConsentService;
import com.hrms.service.PatientService;
import com.hrms.service.UserService;
import com.hrms.ui.AdminMenu;
import com.hrms.ui.AuthMenu;
import com.hrms.ui.ConsoleIO;
import com.hrms.ui.PatientMenu;
import com.hrms.util.AppLogger;
import com.hrms.util.Database;
import com.hrms.util.Tx;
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

        AuditService auditService = new AuditService(auditDao, patientDao);
        AccessPolicy accessPolicy = new AccessPolicy(consentDao, doctorDao, auditService);
        AuthService authService = new AuthService(userDao, patientDao, doctorDao, auditService, Tx::run);
        UserService userService = new UserService(
                userDao, doctorDao, patientDao, auditService, accessPolicy, Tx::run);
        PatientService patientService = new PatientService(
                patientDao, doctorDao, userDao, auditService, accessPolicy, Tx::run);
        ConsentService consentService = new ConsentService(
                consentDao, doctorDao, patientDao, userDao, auditService, accessPolicy, Tx::run);

        ConsoleIO io = new ConsoleIO();
        AdminMenu adminMenu = new AdminMenu(io, userService, auditService, authService);
        PatientMenu patientMenu = new PatientMenu(io, patientService, consentService, auditService, authService);
        AuthMenu authMenu = new AuthMenu(io, authService, adminMenu);
        authMenu.setPatientMenuHandler(patientMenu::show);
        authMenu.start();

        LOG.info("HRMS shutting down");
    }
}
