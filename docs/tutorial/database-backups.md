# Tutorial: Configure and run a database backup

Configure a local backup schedule, run one backup immediately, and verify the
result.

## Before you start

- Start with a working JAVARA installation and PostgreSQL database.
- Choose an encrypted filesystem outside the repository for local backups.
- Keep the database name, user, password, and backup destination available.

## 1. Configure backups

Run the setup command:

```bash
make backup-setup
```

Answer the prompts:

1. Enter the same PostgreSQL connection details used by the running JAVARA
   instance.
2. Choose `custom` or `plain` dump format.
3. Choose the encrypted filesystem destination.
4. Enter an absolute backup directory outside the repository.
5. Choose the schedule and retention period.
6. Confirm the expired-token cleanup grace period.

The setup checks database access and installs the schedule. It does not create
a backup yet. Settings are saved in the Git-ignored
`config/backup.env`.

## 2. Run and check a backup

Create a backup immediately:

```bash
make backup-run
```

Check the command output for the completed backup path, then verify the file
exists at that path. Keep the backup outside the repository and protect it
like the database itself.

To disable the scheduled job without deleting backup files, run
`make backup-disable`. See [Getting Started: optional database backups](../guide/getting-started.md#optional-database-backups)
for S3 options and retention details.
