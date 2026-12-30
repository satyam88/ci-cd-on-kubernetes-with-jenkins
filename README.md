# CI/CD on Kubernetes with Jenkins

A **Jenkins multibranch pipeline** that builds a Spring Boot app, pushes its Docker image to **Amazon ECR**, and deploys it to **Kubernetes** with **Helm**.

The main idea is **build once, promote the same image**. Only the `dev` branch builds an image. Pre-production and production deploy that exact image tag and never rebuild it.

## How it works

```mermaid
flowchart LR
    subgraph dev [dev branch]
        A[Maven build and test] --> B[Docker build] --> C[Push to ECR] --> D[Helm deploy to DEV]
    end
    subgraph preprod [preprod branch]
        E[Check the image tag] --> F[Helm deploy to PREPROD]
    end
    subgraph prod [prod branch]
        G[Check the image tag] --> H{Manual approval} --> I[Helm deploy to PROD]
    end
    D -->|same image tag| E
    F -->|same image tag| G
```

| Branch | What Jenkins does |
|---|---|
| `dev` | Builds, tests, creates an image tagged `dev-mshopping-v1.<build number>`, pushes it and deploys to DEV |
| `preprod` | Takes an `IMAGE_TAG`, checks that it exists in ECR and deploys it to PREPROD |
| `prod` | Takes an `IMAGE_TAG`, waits for a person to approve, checks the image and deploys it to PROD |

## Safety features

- **Automatic rollback:** `helm upgrade --atomic` goes back to the previous version if a deployment fails.
- **Image checks:** the pipeline accepts only tags built by `dev`, and stops early if the image isn't in ECR.
- **Production approval:** nobody can deploy to production without a manual approval step.
- **Rolling updates:** new pods must pass a readiness check before they receive traffic.
- **Non-root container:** the app runs as its own user.

## What gets deployed

One Helm chart serves all three environments. Each has its own values file and its own namespace, such as `dev-mshopping`.

| Resource | Purpose |
|---|---|
| Deployment | Runs the app with health checks and CPU and memory limits |
| Service | Internal address for the app |
| Ingress | HTTPS access through NGINX, with certificates from cert-manager |
| HorizontalPodAutoscaler | Scales from 2 to 10 pods at 80% CPU |
| ConfigMap | App settings; pods restart automatically when they change |
| ServiceAccount | Identity for the pods |

## Project layout

```
├── Jenkinsfile          Pipeline for all branches
├── Dockerfile           Java 21 image, non-root user
├── helm/mshopping/      Helm chart and one values file per environment
├── src/                 Spring Boot app and test
└── pom.xml              Maven build
```

## Run the app on your computer

You need JDK 21 or newer.

```bash
./mvnw clean package
java -jar target/mshopping-0.0.1-SNAPSHOT.jar
```

Then try it:

```bash
curl http://localhost:8080/api/hello
curl "http://localhost:8080/api/items?category=ELECTRONICS"
```

| Request | What it does |
|---|---|
| `GET /api/items` | Lists items, with an optional `category` filter |
| `GET /api/items/{id}` | Returns one item, or 404 |
| `POST /api/items` | Adds an item |
| `PUT /api/items/{id}/stock` | Updates the stock |
| `DELETE /api/items/{id}` | Removes an item |
| `GET /api/categories` | Lists the categories |

The items are kept in memory, so they reset when the app restarts.

## Check the Helm chart

```bash
helm lint helm/mshopping -f helm/mshopping/values-dev.yaml --set-string image.tag=dev-mshopping-v1.1
helm template demo helm/mshopping -f helm/mshopping/values-dev.yaml --set-string image.tag=dev-mshopping-v1.1
```

## Set up Jenkins

1. Give the Jenkins agent Docker, Helm and access to your Kubernetes cluster.
2. Add a Maven tool named `maven_3.9.16`.
3. Add an AWS credential with the ID `ecr-credentials` that can push to ECR.
4. Create an ECR repository named `mshopping`.
5. Set your own AWS account ID and region in the `Jenkinsfile` and `helm/mshopping/values.yaml`, and your own hostnames in the `values-*.yaml` files.
6. Create a multibranch pipeline job for this repository, with `dev`, `preprod` and `prod` branches.

The cluster needs the NGINX Ingress Controller, cert-manager with a `letsencrypt-prod` issuer, and Metrics Server for autoscaling.

> This is a demo project. The database and Kafka settings are dummy values that the app doesn't use.
