# 🛒 Grocery Shop Management System

A Java-based Windows desktop application designed to manage the daily operations of a single grocery shop and one billing counter. The system integrates sales, purchases, inventory, customer credit, supplier accounts, payments, returns, and cash management through a centralized SQLite database.

It also implements a custom linked-node Queue to manage active inventory order as part of its data structures coursework.

## 📌 Project Overview

**Grocery Shop Management System** is designed to simplify grocery store operations by providing an integrated platform for managing products, billing, inventory, financial transactions, customer records, and supplier accounts.

The application uses JavaFX for its desktop interface and SQLite for persistent data storage.

## 🚀 Project Status

**Current Version:** 0.2.1  
**Last Updated:** 4 November 2026  
**Platform:** Windows Desktop

Version 0.2.1 includes working modules for:

- Billing
- Stock Management
- Purchases
- Customer Management
- Supplier Management
- Accounts
- Reports
- Notifications
- Settings

### Key Capabilities

- Weight, count, and pack unit conversions
- Batch and expiry tracking
- Customer and supplier ledgers
- Partial payments and advance payments
- Sales and purchase returns
- Cash closing
- Saved billing drafts
- Account statements
- Receipt printing and export
- Daily database backups
- Validated database restoration
- Optional owner PIN access

## 🛠️ Technologies Used

| Technology | Purpose |
|---|---|
| Java | Core application development |
| JavaFX | Desktop user interface |
| SQLite | Database management |
| Maven | Dependency and build management |
| Custom Linked-Node Queue | Inventory order management |
| JUnit / Automated Tests | Application verification |

## 📂 Application Structure

```text
GroceryShop/
├── docs/
│   ├── PRD.md
│   ├── ARCHITECTURE.md
│   ├── DATA_MODEL.md
│   ├── WORKFLOWS.md
│   ├── UI_UX.md
│   ├── DESIGN_SYSTEM.md
│   ├── TEST_PLAN.md
│   ├── VERIFICATION.md
│   ├── DEPLOYMENT.md
│   └── USER_GUIDE.md
├── dist/
│   └── 0.2.1/
│       └── GroceryShop/
├── src/
├── pom.xml
├── mvnw.ps1
├── run.ps1
└── package.ps1
```

*This is an overview; the exact source folder structure may contain additional files.*

## ▶️ Running the Application

### Option 1: Portable Windows Application

1. Navigate to `dist/0.2.1/GroceryShop`.
2. Open `GroceryShop.exe`.
3. The application includes its Java runtime.

Copy the complete application folder when moving it to another Windows computer.

**Note:** Clean second-PC validation has not yet been performed.

### Option 2: Run from Source

Development requirements:

- JDK 21 or newer
- Maven 3.9.11 (bootstrapped through the project)
- Windows development environment

Run the following PowerShell commands:

```powershell
./mvnw.ps1 test
./mvnw.ps1 test '-Dshop.uiTests=true'
./run.ps1
./package.ps1 -VerifyUI
```

## 💾 Database & Data Storage

The application uses SQLite for persistent storage.

Default database location:

```text
%LOCALAPPDATA%\GroceryShop\shop.db
```

The application supports:

- Database schema migrations
- Daily backups
- Validated database restoration
- Persistent transaction drafts
- Customer and supplier account records

Copying the application does not transfer existing shop records. Use the Backup and Restore functionality.

## 🧪 Testing & Verification

The verification suite includes:

- Domain logic tests
- Database tests
- Migration tests
- Credential tests
- JavaFX control workflow tests

For detailed evidence and known limitations, see [Verification Results](docs/VERIFICATION.md).

## ⚠️ Current Limitations

Transparency about unfinished and externally dependent features:

- AI functionality requires a compatible provider and API key.
- Automatic WhatsApp/SMS delivery requires an external provider or gateway.
- Monthly reminder preparation works locally.
- Separate cashier permissions are not implemented.
- Receipt printers and scanner hardware require actual device validation.
- Opening stock and account balances must be reconciled before live shop usage.
- Clean second-PC deployment validation remains pending.

## 📚 Documentation

Detailed project documentation:

| Document | Description |
|---|---|
| [Product Requirements](docs/PRD.md) | Project scope and requirements |
| [Shop Workflows](docs/WORKFLOWS.md) | Billing, purchases, returns and closing |
| [Architecture](docs/ARCHITECTURE.md) | Application architecture |
| [Data Model](docs/DATA_MODEL.md) | Database structure and consistency |
| [UI & UX](docs/UI_UX.md) | Interface design and navigation |
| [Design System](docs/DESIGN_SYSTEM.md) | Theme and reusable components |
| [Queue Requirements](docs/QUEUE_REQUIREMENTS.md) | Data structures implementation |
| [Deployment Guide](docs/DEPLOYMENT.md) | Packaging and backup procedures |
| [Verification Results](docs/VERIFICATION.md) | Test evidence and limitations |
| [Roadmap](docs/ROADMAP.md) | Development milestones |
| [User Guide](docs/USER_GUIDE.md) | Application usage and setup |

## 🔒 Security & Privacy

- Do not commit API keys or credentials.
- Do not upload real customer information.
- Do not commit database or backup files.
- Use synthetic records for screenshots and demonstrations.

## 🔮 Future Improvements

Potential improvements include:

- Separate cashier permissions
- External messaging integration
- Further AI-assisted reporting
- Additional deployment validation
- Expanded hardware integration

These are potential improvements, not claims of implemented functionality.

## 👨‍💻 Developer

**Muhammad Rehan**

Software Engineering Student  
Mehran University of Engineering & Technology (MUET), SZAB Campus

---

*Developed as a Java desktop application combining database management, software engineering practices, and data structures.*

