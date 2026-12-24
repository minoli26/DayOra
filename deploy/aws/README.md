# Deploying DayOra to AWS (E00)

```text
Internet ──HTTPS──▶ Application Load Balancer ──▶ ECS Fargate task ┬ nginx (frontend, security headers, /api proxy)
                                                                   └ Spring Boot (backend) ──▶ RDS PostgreSQL 16 + pgvector
                                                                                            ├─▶ ElastiCache Redis
                                                                                            ├─▶ S3 (receipts, lecture files)
                                                                                            └─▶ Anthropic API (optional)
Secrets Manager: database password, JWT key, Anthropic key        CloudWatch Logs: both containers
```

| File | What it creates |
|------|-----------------|
| `bootstrap.yml` | Once: ECR repositories (scan on push, immutable tags), the app security group, the GitHub OIDC role for deployments and the role CloudFormation uses. |
| `../rds-postgres.yml` | Once: PostgreSQL 16 on RDS (encrypted, private, daily backups with point-in-time restore, generated password in Secrets Manager). |
| `app.yml` | Every deployment: ECS cluster, task (frontend + backend), load balancer (HTTP→HTTPS with a certificate), Redis, private S3 bucket with CORS, JWT secret, logs, least-privilege roles. |

## First deployment

1. Pick a region (e.g. `ap-south-1`, Mumbai, closest to Sri Lanka) and the default VPC; note its id, CIDR and two
   public subnets.
2. Create the bootstrap stack:
   `aws cloudformation deploy --stack-name dayora-bootstrap --template-file deploy/aws/bootstrap.yml --capabilities CAPABILITY_IAM --parameter-overrides VpcId=vpc-… GitHubRepository=<owner>/<repo>`
3. Create the database with `BackendSecurityGroupId` = the bootstrap output `AppSecurityGroupId`:
   `aws cloudformation deploy --stack-name dayora-db --template-file deploy/rds-postgres.yml --parameter-overrides VpcId=vpc-… SubnetIds=subnet-a,subnet-b BackendSecurityGroupId=sg-…`
4. Optional: store the Anthropic API key: `aws secretsmanager create-secret --name dayora/anthropic --secret-string <key>`;
   optional: an ACM certificate for your domain.
5. In GitHub → Settings → Environments, create `production` (add yourself as required reviewer), and set these
   repository **variables** (no secrets are needed):

   | Variable | Value |
   |----------|-------|
   | `AWS_REGION` | e.g. `ap-south-1` |
   | `AWS_DEPLOY_ROLE_ARN`, `AWS_CFN_ROLE_ARN` | bootstrap outputs `DeployRoleArn`, `CloudFormationRoleArn` |
   | `AWS_VPC_ID`, `AWS_VPC_CIDR`, `AWS_PUBLIC_SUBNET_IDS` | the VPC and two subnets (`subnet-a,subnet-b`) |
   | `AWS_APP_SECURITY_GROUP_ID` | bootstrap output `AppSecurityGroupId` |
   | `AWS_DB_ENDPOINT`, `AWS_DB_SECRET_ARN` | database outputs `Endpoint`, `PasswordSecret` |
   | `AWS_MAIL_HOST`, `AWS_MAIL_FROM`, `AWS_MAIL_SECRET_ARN` | the mail service, see step 5b. **Without them nobody can reset a forgotten password.** |
   | `AWS_CERTIFICATE_ARN`, `AWS_DOMAIN_NAME`, `AWS_ANTHROPIC_SECRET_ARN` | optional |

5b. Emails (password reset, reminders): verify your sender address or domain in Amazon SES, ask SES to leave the
   sandbox, create SMTP credentials there and store them:
   `aws secretsmanager create-secret --name dayora/mail --secret-string '{"username":"…","password":"…"}'`.
   Then set `AWS_MAIL_HOST` (e.g. `email-smtp.ap-south-1.amazonaws.com`), `AWS_MAIL_FROM` and `AWS_MAIL_SECRET_ARN`.
   Any other SMTP server with STARTTLS on port 587 works too.
6. Run the **E00 Cloud Deployment** workflow (or push to `main`). It lints the templates, builds and pushes both
   images tagged with the commit, deploys `app.yml` and waits until `/api/health` answers. The URL is in the job
   summary. A failed deployment rolls back by itself (ECS circuit breaker).
7. Load the demo data once, if wanted: run a one-off task with the backend image and the command `--demo-seed`
   (ECS console → Run task, or `aws ecs run-task … --overrides` with `"command":["--demo-seed"]`).

## Costs and clean-up

Roughly USD 60–80 a month in `ap-south-1` when running all the time (Fargate 1 vCPU / 2 GB, load balancer,
db.t4g.micro, cache.t4g.micro). Set `DesiredCount=0` between demos, or delete the `dayora-app` stack; the database
keeps a final snapshot and the uploads bucket is retained.

## Security notes

No AWS keys anywhere: GitHub uses OIDC limited to `main` and the `production` environment; the containers use
task roles. The database and Redis only accept the app's security group; the bucket blocks all public access and
is only reached with short-lived presigned URLs. Secrets are injected by ECS from Secrets Manager and never appear
in the template or the image.
