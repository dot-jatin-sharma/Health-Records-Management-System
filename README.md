# Health Records Management System (HRMS)

A Java 17 console application with MySQL 8 for managing patient health records, doctor consultations, and patient-controlled consent.

## Prerequisites

- **JDK 17** (or newer)
- **Maven 3.9+**
- **MySQL 8**

## Database Setup

1. Create the database schema (13 InnoDB tables):

```bash
mysql -u root -p < db/schema.sql
```

2. Load the demo seed data:

```bash
mysql -u root -p hrms < db/seed.sql
```

3. Configure database credentials:

```bash
cp db.properties.example db.properties        # then edit url, user, password
```

## Build and Run

```bash
mvn clean package
java -jar target/hrms.jar
```

To run the unit tests:

```bash
mvn -q test
```

To also run the MySQL transaction rollback integration test (`TxIntegrationTest`, T8) against your configured database:

```bash
mvn test -Dhrms.it=true
```

## Default Logins (Seed Data)

| Role | Username | Password | Notes |
| --- | --- | --- | --- |
| ADMIN | `admin` | `Admin@1234` | Forced password change on first login |
| DOCTOR | `dr_rao` | `Demo@1234` | Cardiology (`MED-1001`) |
| DOCTOR | `dr_mehta` | `Demo@1234` | Diabetology (`MED-1002`) |
| PATIENT | `asha_k` | `Demo@1234` | `PAT-000001` (grants to both doctors) |
| PATIENT | `ravi_s` | `Demo@1234` | `PAT-000002` (grant to `dr_rao`) |
| PATIENT | `meera_p` | `Demo@1234` | `PAT-000003` (no grants; tests access denial / emergency access) |

## Architecture

The application strictly follows `ui -> service -> dao -> model`:
- `com.hrms.ui`: Console menus, table formatting, pagination, and input parsing.
- `com.hrms.service`: Business rules, role/consent checks (`AccessPolicy`), transactions, and audit logging.
- `com.hrms.dao` / `com.hrms.dao.jdbc`: Plain JDBC `PreparedStatement` queries only.
- `com.hrms.model`: Plain Java objects and enums.
- `com.hrms.util`: Database connection, transaction runner (`Tx`), `PBKDF2WithHmacSHA256` hashing (`PasswordHasher`), validation, date helpers, session, and `java.util.logging` (`logs/hrms.log`).
