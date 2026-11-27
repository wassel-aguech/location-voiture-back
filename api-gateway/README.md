# API Gateway

Single entry point for the Angular application and the car rental microservices.

## Run

Start the discovery server first, then run:

```bash
..\mvnw.cmd spring-boot:run
```

Gateway URL:

```text
http://localhost:8080
```

The gateway routes requests using Eureka service names. The target services will be added progressively.
