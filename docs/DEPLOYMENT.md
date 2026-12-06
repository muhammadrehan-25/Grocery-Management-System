# Deployment and Operations

## Portable Windows application

Provide a complete application folder containing the executable launcher, libraries, Java/JavaFX runtime and required resources. The target user copies the whole folder, not only the executable. Produce an optional installer using the same application build.

Verify Windows version, CPU architecture and display scaling on the actual computers. Do not promise a single package for every architecture. The target should not need a separate Java/JDK download.

## Data location and transfer

Proposed default: per-user writable application-data storage, separate from program files. This avoids losing shop data during upgrades and prevents writing beside an executable in a protected folder. Confirm whether the owner instead needs a deliberate self-contained data mode on writable removable storage; do not enable it implicitly.

On first launch offer Create Shop or Restore Backup. Copying the program alone must not silently import private data. Transfer an existing shop through a verified backup/restore operation. Warn against using two independent copies as concurrent records of the same shop.

## Hardware

Confirm scanner connection and keyboard-wedge behavior with the actual device. Manual search remains available. Confirm printer model, driver, supported commands, paper width, currency rendering and receipt cut behavior. Printer setup may still be necessary on another PC.

Direct weighing-scale integration is deferred. Manual kg/gram entry is included. Test piece and dozen conversions separately from weighted items.

## Background jobs

Monthly automation requires one-time local task registration with an executable path that remains valid. Moving the portable folder may require repairing that registration. Do not require administrator access unless the selected scheduling scope actually needs it.

Use the shared application rules and job leases. Missed tasks catch up at startup or next scheduled availability. A powered-off PC cannot send on time. SIM SMS also requires the configured phone/gateway to be available.

No scheduled task or message sender is configured during documentation work.

## Backup

Use SQLite's supported consistent backup method rather than blindly copying a live database and ignoring journal/WAL state. Schedule rotating daily copies and a manual Create Backup action. Keep a second copy on a separate physical device when available; another folder on the same disk is not disk-failure protection.

Proposed retention: seven daily and four weekly backups, subject to storage review. Include schema/app version, creation time and integrity metadata. Exclude API secrets from ordinary transferable backups. Store private backups in access-controlled locations.

## Restore and upgrades

Before restore, validate the backup and schema compatibility, stop worker writes, create a current-data safety copy and explain replacement. Verify restored totals and references before resuming operations.

Before upgrade, create a backup and apply versioned migrations. Test an upgrade on a copy. A downgrade must not open a newer schema without a supported recovery plan. Keep the old application package available until the new release is verified.

## Operational guide to prepare later

The [Shop guide](USER_GUIDE.md) now covers setup, billing, accounts, stock, purchases, returns, closing, AI configuration, reminder preparation, backup and transfer. The current package is dist/0.2.1/GroceryShop. External hardware/provider validation is tracked in VERIFICATION.md.
