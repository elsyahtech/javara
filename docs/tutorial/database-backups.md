# Tutorial: Configure and run a database backup

## What you will do

Configure a local backup schedule, run one backup immediately, and verify the
result.

**Difficulty:** Intermediate | **Time:** About 20-30 minutes

## Before you start

- Start with a working JAVARA installation and PostgreSQL database.
- Choose an encrypted filesystem outside the repository for local backups.
- Use the same PostgreSQL connection details as the running JAVARA
  installation. If you do not know them, check the `spring.datasource`
  section in your local `config/application.yml` and use the values from
  installation; do not copy credentials from a production system. If a
  setting contains text such as `${DATABASE_PASSWORD}`, it names an
  environment variable; do not enter that placeholder literally.
- Choose an absolute backup directory on that encrypted filesystem. On
  macOS, an external drive often appears under `/Volumes`; on Linux, use the
  directory where your encrypted drive is mounted.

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

Check the command output for the completed backup path. Use the exact path
printed by the command to check that the file exists and is not empty:

```bash
ls -lh /absolute/path/printed/by/the/backup-command
```

Replace the example path with the path from your output. The listing should
show a backup file with a non-zero size. Keep it outside the repository and
protect it like the database itself.

To disable the scheduled job without deleting backup files, run
`make backup-disable`. See [Getting Started: optional database backups](../guide/getting-started.md#optional-database-backups)
for S3 options and retention details.
