# RUPIX — Java-Based UPI Payment, Merchant Settlement & Freelancer Escrow System

RUPIX is a modular, terminal-based Java application that simulates three connected financial workflows:

- UPI-style wallet management and person-to-person payments.
- Merchant payments and settlement processing.
- Freelancer escrow and milestone-based payments.

The project demonstrates Core Java, Object-Oriented Programming, Collections, Multithreading, Synchronization, Exception Handling, JDBC, and MySQL database integration.



## 1. Project Objectives

- Register users and manage their wallets.
- Support UPI-style transfers between registered users.
- Process merchant payments and calculate settlement deductions.
- Manage freelancer projects through escrow and milestones.
- Demonstrate concurrent payment operations and synchronization.
- Store and retrieve application records using JDBC and MySQL.
- Maintain consistency during database payment operations.

## 2. Technology Stack

| Technology | Purpose |
|---|---|
| Java | Application development |
| JDBC | Java–database connectivity |
| MySQL | Relational database |
| MySQL Connector/J | JDBC driver |
| Java Collections | Data organisation |
| Java Multithreading | Concurrent payment execution |
| IntelliJ IDEA | Development environment |
| Git & GitHub | Version control and collaboration |

## 3. Application Modules

### Module 1 — UPI and Wallet Management

Responsible for user registration, wallet creation, balance management, and UPI-style transfers.

Main classes:
- `User.java`
- `Wallet.java`
- `Transaction.java`
- `WalletService.java`
- `PaymentService.java`
- `PaymentTask.java`
- `ConcurrencyDemo.java`
- `PaymentMenu.java`

Features:
- User registration with unique UPI IDs.
- Wallet creation and balance management.
- Adding money to wallets.
- UPI-style person-to-person transfers.
- Transaction history.
- Payment validation and exception handling.
- Concurrent payment execution.

## 4. System Architecture and Application Workflow

RUPIX follows a modular, service-oriented structure that separates user interaction, business logic, and database operations.

### High-Level Architecture

```mermaid
flowchart TD
    A[Main Application] --> B[Terminal Menus]

    B --> C[UPI and Wallet Module]
    B --> D[Merchant Settlement Module]
    B --> E[Freelancer Escrow Module]

    C --> F[Service Layer]
    D --> F
    E --> F

    F --> G[JDBC Database Layer]
    G --> H[(MySQL Database)]
```

### Application Workflows

**1. UPI Wallet Workflow**
- Register a user and create a wallet.
- Add money to the wallet.
- Validate the payment amount and available balance.
- Process transfers between registered users.
- Record transaction details in the database.

**2. Merchant Settlement Workflow**
- Register a merchant.
- Process customer-to-merchant payments.
- Calculate the applicable Merchant Discount Rate (MDR).
- Determine the final settlement amount.
- Maintain settlement records.

**3. Freelancer Escrow Workflow**
- Create a freelancer project.
- Fund the project through escrow.
- Divide the project into milestones.
- Track milestone completion and approval.
- Release the corresponding payment after approval.

### Architectural Design Principles

- **Modularity:** Each financial workflow has its own module.
- **Encapsulation:** Business operations are handled through service classes.
- **Separation of Concerns:** Menus, services, models, and database operations have separate responsibilities.
- **Data Persistence:** JDBC connects application operations with MySQL.
- **Consistency:** Database transactions help maintain reliable payment operations.

## Project Directory Structure

The project follows a modular Java package structure to keep application components organized and maintainable.

```text
rupix-java-project/
│
├── src/
│   └── com/
│       └── rupix/
│           ├── Main.java
│           │
│           ├── model/
│           │   ├── User.java
│           │   ├── Wallet.java
│           │   ├── Transaction.java
│           │   ├── Merchant.java
│           │   ├── MerchantPayment.java
│           │   ├── Settlement.java
│           │   ├── EscrowProject.java
│           │   └── Milestone.java
│           │
│           ├── service/
│           │   ├── WalletService.java
│           │   ├── PaymentService.java
│           │   ├── MerchantService.java
│           │   ├── SettlementService.java
│           │   ├── EscrowService.java
│           │   └── MilestoneService.java
│           │
│           └── database/
│               └── DatabaseConnection.java
│
├── database/
│   └── rupix_db.sql
│
├── lib/
│
└── README.md
```

### Package Responsibilities

| Component | Responsibility |
|---|---|
| `Main.java` | Application entry point |
| Model | Represents application entities and their data |
| Service | Implements business logic and payment operations |
| Database | Manages JDBC connectivity |
| `database/` | Contains the MySQL schema script |
| `lib/` | Holds locally configured dependencies |

### Design Benefits

- Improves code organization.
- Separates business logic from user interaction.
- Makes individual modules easier to maintain.
- Supports collaboration between team members.
- Simplifies debugging and future enhancements.

  
### Module 2 — Merchant Payment and Settlement

Responsible for merchant registration, customer payments, MDR calculation, and settlement processing.

Main classes include:
- `Merchant.java`
- `MerchantPayment.java`
- `Settlement.java`
- `MerchantService.java`
- `SettlementService.java`
- `MerchantMenu.java`

Features:
- Merchant registration.
- Customer-to-merchant payments.
- Merchant Discount Rate (MDR) calculation.
- Settlement amount calculation.
- Settlement processing and records.

**Settlement calculation**

MDR = Payment Amount × (MDR Rate / 100)

Settlement Amount = Payment Amount − MDR

### Module 3 — Freelancer Escrow and Milestone Management

Responsible for project funding and milestone-based payment releases.

Main classes include:
- `EscrowProject.java`
- `Milestone.java`
- `EscrowService.java`
- `MilestoneService.java`
- `EscrowMenu.java`

Features:
- Freelancer project creation.
- Escrow funding.
- Milestone creation and tracking.
- Milestone approval.
- Payment release.
- Escrow status management.

## 4. Database Architecture

RUPIX uses MySQL for persistent application data through JDBC.

The database schema is available at:

`database/rupix_db.sql`

The schema contains eight tables:

| Table | Purpose |
|---|---|
| `users` | Registered users |
| `wallets` | User wallet balances |
| `transactions` | Payment transaction records |
| `merchants` | Merchant information |
| `merchant_payments` | Customer-to-merchant payments |
| `settlements` | Merchant settlement records |
| `escrow_projects` | Freelancer escrow projects |
| `milestones` | Project milestone information |

The database uses relational constraints and InnoDB tables to support transactional operations.

### JDBC Connection

The application connects to MySQL using:

`src/com/rupix/database/DatabaseConnection.java`

The connection configuration uses:
- JDBC URL
- Database username
- `DB_PASSWORD` environment variable

The database password should not be hardcoded or committed to GitHub.

## 5. Setup and Installation

### Prerequisites

- Java Development Kit (JDK)
- IntelliJ IDEA or another Java IDE
- MySQL Server
- MySQL Workbench (recommended)
- MySQL Connector/J JDBC driver
- Git

### Step 1 — Clone the repository

```bash
git clone https://github.com/radhika200gupta-tech/rupix-java-project.git
cd rupix-java-project
```

### Step 2 — Create the database

Open MySQL Workbench and execute:

```sql
CREATE DATABASE rupix_db;
```

Select the `rupix_db` schema, open `database/rupix_db.sql`, and execute the schema script.

**Important:** The SQL script contains table-drop statements. Do not execute it against a database containing data you want to preserve.

### Step 3 — Configure MySQL credentials

Create a dedicated MySQL user for the application, or use an existing development account.

Grant access to the RUPIX database:

```sql
GRANT ALL PRIVILEGES
ON rupix_db.*
TO 'rupix_user'@'localhost';

FLUSH PRIVILEGES;
```

If the account does not exist, create it first and choose your own password. Never share or commit that password.

### Step 4 — Add MySQL Connector/J

Download MySQL Connector/J from the official MySQL website.

In IntelliJ IDEA:

1. Open Project Structure.
2. Select Modules.
3. Open Dependencies.
4. Add the downloaded Connector/J JAR.
5. Apply the changes.

The local `lib/` directory is ignored by Git, so each developer must configure the JDBC driver on their own machine.

### Step 5 — Configure DatabaseConnection.java

Check the JDBC URL and username against your local MySQL setup.

Example:

```java
private static final String URL =
        "jdbc:mysql://localhost:3306/rupix_db";

private static final String USER = "rupix_user";

private static final String PASSWORD =
        System.getenv("DB_PASSWORD");
```

### Step 6 — Set the database password

In IntelliJ IDEA:

1. Open Run → Edit Configurations.
2. Select the RUPIX application configuration.
3. Add an environment variable named `DB_PASSWORD`.
4. Enter your local MySQL password as its value.
5. Save the configuration.

Do not commit passwords, `.env` files, or personal database configuration.

### Step 7 — Run the application

Run `src/com/rupix/Main.java` from IntelliJ IDEA.

## 6. JDBC and Transaction Management

The application uses JDBC to interact with MySQL.

Key JDBC concepts include:

- `Connection` for database connectivity.
- `PreparedStatement` for parameterised SQL queries.
- `ResultSet` for retrieving query results.
- `executeQuery()` for reading records.
- `executeUpdate()` for insert, update, and delete operations.
- Commit and rollback for transactional operations.

Payment operations use database transactions to coordinate related balance updates and transaction records.

## 7. Multithreading and Synchronization

RUPIX demonstrates concurrent payment execution using Java threads.

Key components:

- `PaymentTask` implements `Runnable`.
- `ConcurrencyDemo` starts multiple payment threads.
- `PaymentService` coordinates payment operations.
- Synchronization helps protect shared wallet operations.
- Database transactions and row locking help protect concurrent database updates.

The demonstration illustrates why concurrent payment systems must prevent invalid balance changes.

## 8. Exception Handling and Validation

The application uses exception handling to manage invalid operations, including:

- Insufficient wallet balance.
- Invalid payment amounts.
- Invalid merchant operations.
- Invalid escrow operations.

Input validation and database error handling help prevent unsuccessful operations from being treated as successful transactions.

## 9. Team Structure

RUPIX is developed collaboratively by a three-member team.

| Member | Responsibility |
|---|---|
| Member 1 | UPI, Wallet and Payment |
| Member 2 | Merchant Payments and Settlements |
| Member 3 | Freelancer Escrow and Milestones |

Shared services and database integration are coordinated across the modules.

## 10. Testing

The application should be tested for:

- User and merchant registration.
- Wallet creation and balance updates.
- Successful and unsuccessful transfers.
- Insufficient balance and invalid amounts.
- Concurrent payment execution.
- Merchant payment and settlement calculations.
- Escrow funding and milestone releases.
- Database persistence after application restart.
- Consistency between wallet balances and transaction records.

## 11. Limitations

- RUPIX is a terminal-based academic simulation.
- It does not process real financial transactions.
- It does not connect to actual UPI or banking infrastructure.
- It does not integrate with external payment gateways.
- Each developer uses a local MySQL database during development unless a shared environment is separately configured.

## 12. Future Enhancements

- Improved transaction reporting and filtering.
- Enhanced settlement reconciliation.
- Additional concurrency demonstrations.
- Improved authentication and access control.
- Graphical user interface.
- Further database testing and recovery mechanisms.

  ## Java Concepts and Their Implementation

RUPIX applies fundamental Java programming concepts across its financial modules.

| Java Concept | Implementation in RUPIX |
|---|---|
| Object-Oriented Programming | Model classes such as User, Wallet, Merchant and EscrowProject |
| Encapsulation | Private data members and controlled access through methods |
| Collections Framework | Managing and organising application data |
| Exception Handling | Handling invalid payments and insufficient balances |
| Multithreading | Executing concurrent payment tasks |
| Runnable Interface | Implemented by PaymentTask |
| Synchronization | Protecting shared wallet operations |
| JDBC | Connecting Java application logic with MySQL |
| PreparedStatement | Executing parameterised SQL operations |
| ResultSet | Processing retrieved database records |
| SQL Transactions | Maintaining consistency through commit and rollback |
| File Handling | Reading and writing application files where implemented |
| Lambda Expressions | Functional programming demonstrations where implemented |
| Stream API | Processing collections where implemented |

### Integration of Concepts

These concepts work together to support the application's financial workflows. Object-oriented design organises entities and business logic, collections help manage application data, multithreading demonstrates concurrent execution, and JDBC connects the application with persistent MySQL storage.

Exception handling and database transactions help manage unsuccessful operations and maintain data consistency.

## Database Design and Entity Relationships

RUPIX uses a relational MySQL database to maintain structured information across its three financial modules.

### Database Entities

The database consists of eight primary tables:

| Entity | Description |
|---|---|
| Users | Stores registered user information |
| Wallets | Maintains wallet details and balances |
| Transactions | Records UPI payment activities |
| Merchants | Stores merchant information |
| Merchant Payments | Maintains customer-to-merchant payment records |
| Settlements | Stores merchant settlement details |
| Escrow Projects | Maintains freelancer project and funding information |
| Milestones | Tracks individual project milestones |

### Relationship Overview

- A user is associated with a wallet.
- Wallet transactions maintain payment history.
- Merchant payments are associated with registered merchants.
- Settlement records maintain merchant payment deductions and payouts.
- Escrow projects contain milestone information.
- Milestones track the progress of individual escrow projects.

### Database Integrity

RUPIX uses relational database concepts to maintain data consistency:

- Primary keys uniquely identify records.
- Foreign keys establish relationships between related tables.
- Constraints help enforce data validity.
- InnoDB supports transactional database operations.
- JDBC provides connectivity between Java services and MySQL.

### Database Transaction Management

Payment-related database operations use transaction management to coordinate related updates.

The main JDBC transaction operations include:

- `setAutoCommit(false)` — disables automatic transaction commits.
- `commit()` — permanently saves successful changes.
- `rollback()` — reverses uncommitted changes after failure.

These mechanisms help maintain consistency across related financial database operations.
## 13. Conclusion

RUPIX integrates wallet payments, merchant settlements, and freelancer escrow into one modular Java application.

By combining Core Java, JDBC, MySQL, Object-Oriented Programming, Collections, Multithreading, Synchronization, and exception handling, the project demonstrates practical software development concepts through a financial-system simulation.
