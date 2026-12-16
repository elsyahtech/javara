.PHONY: install setup tenant-setup server-setup db-setup tls-setup mtls-setup security-setup jwt-setup run test test-setup-scripts build db-up db-down db-reset psql redis-cli backup-setup backup-run backup-disable

install:
	bash scripts/install.sh

setup:
	bash scripts/java-install.sh
	bash scripts/setup.sh

tenant-setup:
	bash scripts/tenant-setup.sh

server-setup:
	bash scripts/server-setup.sh

db-setup:
	bash scripts/database-setup.sh

tls-setup:
	bash scripts/tls-setup.sh

mtls-setup:
	bash scripts/mtls-setup.sh

security-setup:
	bash scripts/security-setup.sh

jwt-setup:
	bash scripts/jwt-setup.sh

run:
	bash scripts/maven.sh spring-boot:run

test:
	#bash scripts/test-setup-scripts.sh
	bash scripts/maven.sh clean test

test-setup-scripts:
	bash scripts/test-setup-scripts.sh

build:
	bash scripts/maven.sh clean package

run-jar:
	SPRING_CONFIG_ADDITIONALLOCATION=optional:file:./config/ java -jar target/javara-0.0.1-SNAPSHOT.jar

db-up:
	bash scripts/docker-compose.sh up -d

db-down:
	bash scripts/docker-compose.sh down

db-reset:
	bash scripts/db-reset.sh

psql:
	bash scripts/docker-compose.sh exec postgres sh -c 'exec psql -U "$$POSTGRES_USER" -d "$$POSTGRES_DB"'

redis-cli:
	bash scripts/docker-compose.sh exec redis sh -c 'REDISCLI_AUTH="$$REDIS_PASSWORD" exec redis-cli --no-auth-warning'

backup-setup:
	bash scripts/backup-setup.sh

backup-run:
	bash scripts/backup-run.sh

backup-disable:
	bash scripts/backup-disable.sh

gen-shasum:
	shasum -a 256 target/javara-0.0.1-SNAPSHOT.jar