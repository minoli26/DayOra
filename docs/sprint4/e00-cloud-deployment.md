# E00 Cloud deployment (AWS)

Branch `feature/E00-cloud-deployment` · independent of the other Sprint 4 branches.

| What | How |
|------|-----|
| Architecture | One ECS Fargate service; each task runs the nginx frontend and the Spring Boot backend side by side, behind an Application Load Balancer (HTTP → HTTPS when a certificate is given). RDS PostgreSQL 16 with pgvector (`deploy/rds-postgres.yml`, from E29), ElastiCache Redis, a private S3 bucket for uploads, Secrets Manager for the database password, JWT key and Anthropic key, CloudWatch Logs. |
| Templates | `deploy/aws/bootstrap.yml` (ECR, app security group, GitHub OIDC deploy role), `deploy/aws/app.yml` (everything that runs). All three templates pass `cfn-lint`. |
| Pipeline | `.github/workflows/e00-cloud-deployment.yml`: lints the templates, checks that the frontend image renders its nginx config with the ECS settings, builds the backend image; on `main` (or by hand) and only when the AWS variables are set it pushes both images to ECR, deploys `app.yml` and smoke-tests `/api/health`. |
| App changes | nginx reads the backend address from `BACKEND_ORIGIN` (Compose default `http://backend:8080`, ECS `http://127.0.0.1:8080`); S3 uses the ECS task role when no access key is set, so production has no stored AWS keys. |
| Security | OIDC instead of AWS keys in GitHub, limited to `main` and the `production` environment; least-privilege task roles; database and Redis only reachable from the app; bucket private with presigned URLs; secrets injected by ECS. |

**Status:** the templates and the pipeline are ready and checked, but nothing has been deployed: creating the AWS
resources costs money and needs the account owner's decision. `deploy/aws/README.md` lists the steps (about 30
minutes) and the monthly cost.
