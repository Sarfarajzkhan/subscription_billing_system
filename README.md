# Subscription Billing System

A multi-module **Spring Boot 3 / Java 21** REST API for running a SaaS subscription business: product catalog and plans, free trials, coupon discounts, metered usage with overage billing, automated invoicing, and **Razorpay** payments, all behind **JWT-based, role-based access control**.

![Java](https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.4-6DB33F?logo=springboot&logoColor=white)
![Spring Security](https://img.shields.io/badge/Spring%20Security-JWT-6DB33F?logo=springsecurity&logoColor=white)
![Hibernate](https://img.shields.io/badge/JPA-Hibernate-59666C?logo=hibernate&logoColor=white)
![MySQL](https://img.shields.io/badge/MySQL-8-4479A1?logo=mysql&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-multi--module-C71A36?logo=apachemaven&logoColor=white)
![Razorpay](https://img.shields.io/badge/Payments-Razorpay-0C2451?logo=razorpay&logoColor=white)

---

## Table of Contents

- [Key Features](#key-features)
- [Tech Stack](#tech-stack)
- [Architecture](#architecture)
- [Project Structure](#project-structure)
- [Data Model](#data-model)
- [Roles and Access Control](#roles-and-access-control)
- [API Endpoints](#api-endpoints)
- [Getting Started](#getting-started)
- [Build and Test](#build-and-test)
- [Future Improvements](#future-improvements)

---

## Key Features

- **Authentication and RBAC**: stateless JWT auth (JJWT), BCrypt password hashing, and five roles (`customer`, `support`, `finance`, `product`, `it_admin`), enforced through URL rules in the security filter chain and `@PreAuthorize`. Customers can only see their own data; the controllers check ownership against the JWT.
- **Self-service registration**: a sign-up creates the `User` and its `Customer` profile in one `@Transactional` operation. IT admins create employee accounts and can activate, deactivate or reset passwords for users.
- **Catalog management**: SaaS services, and subscription plans with tiers (`basic` / `pro` / `enterprise`), pricing type (`fixed` / `usage_based`), billing cycle (`monthly` / `annual`), trial days and usage limits.
- **Subscription lifecycle**: subscribe (with an optional coupon), upgrade, cancel, and a trial-status view. Each subscription gets a generated API key, and a customer cannot hold two active or trial subscriptions on the same plan.
- **Free trials with automatic conversion**: a scheduled job runs daily and checks each trial against its end date *and* its metered usage limits. A trial becomes `active` and is invoiced if the customer has a payment method on file, and `expired` if not.
- **Metered usage and overage billing**: meters are defined per service and mapped to plans with `freeUnits`, `maxLimit` and `pricePerUnit`. Recording usage computes a usage summary and triggers an invoice when usage goes past the free allowance.
- **Automated invoicing**:
  - Invoice = (base - discount) + 18% tax + usage overage.
  - A duplicate guard allows only one invoice per subscription per billing period.
  - A billing-cycle job runs daily, invoices subscriptions that are due for renewal and moves the renewal date forward.
  - Invoices can be marked paid or overdue.
- **Coupons and discounts**: percentage or fixed-amount coupons with validity windows, `maxUses` / `currentUses` tracking, activate/deactivate, and reuse on recurring invoices while the coupon is still valid.
- **Razorpay payments (test mode)**: the backend creates the order through the Razorpay Orders REST API and verifies the checkout signature with HMAC-SHA256 and a constant-time comparison. A second payment on an invoice that is already paid is rejected with HTTP 409. This uses the JDK `HttpClient`, with no Razorpay SDK.
- **Payment methods**: cards (stores only the last four digits and the brand) and UPI, with a per-customer default.
- **Finance dashboard and reports**: MRR (annual plans normalised to monthly), ARR, active subscriptions, total customers, revenue from paid invoices, counts of paid and pending invoices, and total successful payments.
- **Support tickets**: customers raise tickets, and support staff move them through `OPEN -> IN_PROGRESS -> RESOLVED -> CLOSED`.
- **Audit logging**: business events such as `SUBSCRIPTION_CREATED`, `TRIAL_CONVERTED_ACTIVE`, `TRIAL_EXPIRED` and `INVOICE_GENERATED` are written to an `audit_log` table.

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.3.4 (Web, Data JPA, Validation, Security, Scheduling) |
| Security | Spring Security 6, JWT (`io.jsonwebtoken` JJWT 0.12.x), BCrypt |
| Persistence | Spring Data JPA / Hibernate, MySQL 8 (`mysql-connector-j`) |
| Payments | Razorpay Orders API (test mode), using JDK `java.net.http.HttpClient` and `javax.crypto` HMAC-SHA256 |
| Boilerplate | Lombok |
| Build | Maven (multi-module) |
| Client | CORS is configured for an Angular dev server on `http://localhost:4200`. The frontend is **not** included in this repository. |

## Architecture

The backend is a Maven multi-module project with three layers, so that API contracts are kept separate from their implementations:

```
               +--------------------------+
               |    subscription-main     |  Spring Boot entry point, SecurityFilterChain,
               |  (runnable application)  |  CORS, method security, application.properties
               +------------+-------------+
                            | depends on
               +------------v-------------+
               |   subscription-service   |  @RestController implementations, business services,
               |                          |  Spring Data repositories, JWT filter, Razorpay gateway,
               |                          |  @Scheduled jobs
               +------------+-------------+
                            | depends on
               +------------v-------------+
               |     subscription-api     |  Controller interfaces (API contracts), JPA entities,
               |                          |  request/response DTOs, mappers
               +--------------------------+
```

How a request moves through the application:

`JwtAuthenticationFilter` -> URL/role rules (`SecurityBeansConfig`) -> `*ControllerImpl` -> `*ServiceImpl` -> `*Repository` -> MySQL

## Project Structure

```
subscription_billing_system/
├── backend/
│   ├── pom.xml                         # Parent POM (Spring Boot 3.3.4, Java 21)
│   ├── mvnw / mvnw.cmd                 # Maven wrapper scripts
│   ├── subscription-api/               # Contracts layer
│   │   └── src/main/java/com/subscript/subscription/api/
│   │       ├── controller/             # REST controller interfaces
│   │       ├── model/                  # JPA entities
│   │       └── wrapper/
│   │           ├── request/            # Request DTOs
│   │           ├── response/           # Response DTOs
│   │           └── mapper/             # Entity <-> DTO mappers
│   ├── subscription-service/           # Implementation layer
│   │   └── src/main/java/com/subscript/subscription/service/
│   │       ├── gateway/                # RazorpayGateway
│   │       ├── repository/             # Spring Data JPA repositories
│   │       └── service/
│   │           ├── interfaces/         # Service interfaces
│   │           ├── impl/               # Business logic + scheduled jobs
│   │           ├── restimpl/           # @RestController implementations
│   │           └── security/           # JWT service, filter, UserDetailsService
│   └── subscription-main/              # Bootable application
│       └── src/main/
│           ├── java/.../main/          # SubscriptionBillingSystemApplication, config/
│           └── resources/application.properties
└── ui/                                 # Placeholder (frontend not committed)
```

## Data Model

The data model has 14 JPA entities. Hibernate creates and updates the schema (`ddl-auto=update`).

| Entity (table) | Purpose | Key relationships |
|---|---|---|
| `User` (`users`) | Login identity with role and status | 1:1 with `Customer` (for the customer role) |
| `Customer` (`customers`) | Company/contact profile | belongs to `User`; has many `Subscription`, `Invoice`, `Payment`, `PaymentMethod`, `SupportTicket` |
| `SaasService` (`services`) | A product in the catalog | has many `SubscriptionPlan`, `Meter` |
| `SubscriptionPlan` (`subscription_plans`) | Tier, pricing type, base price, billing cycle, trial days | belongs to `SaasService` |
| `Subscription` (`subscriptions`) | Customer's subscription (`trial`/`active`/`cancelled`/`paused`/`expired`), API key, trial end and renewal dates | belongs to `Customer`, `SaasService`, `SubscriptionPlan` |
| `Meter` (`meters`) | A billable usage metric (name, unit) | belongs to `SaasService` |
| `PlanMeterMapping` (`plan_meter_mapping`) | Free units, max limit and price per unit of a meter on a plan | links `SubscriptionPlan` and `Meter` |
| `UsageData` (`usage_data`) | Recorded usage (API calls, active users, storage, overage) | belongs to `Subscription`, `SaasService`, optional `Meter` |
| `Invoice` (`invoices`) | Base, discount, tax and total amounts; period; due date; status | belongs to `Customer`, `Subscription`, optional `Discount` |
| `Payment` (`payments`) | Amount, method, transaction ID, Razorpay order ID, status | belongs to `Invoice`, `Customer` |
| `PaymentMethod` (`payment_methods`) | Card (last four digits and brand) or UPI, default flag | belongs to `Customer` |
| `Discount` (`discounts`) | Coupon code, percentage or fixed amount, validity, usage cap | referenced by `Invoice` |
| `SupportTicket` (`support_tickets`) | Subject, description, status | belongs to `Customer` |
| `AuditLog` (`audit_log`) | Action, entity type and ID, description, IP address | belongs to `User` |

## Roles and Access Control

| Role | Typical access |
|---|---|
| `customer` | Subscribe, view and cancel own subscriptions, view own invoices and payments, pay through Razorpay, validate coupons, raise and view own support tickets, manage own profile (`/api/customers/me`) |
| `finance` | Invoices, payments, discounts, dashboard, reports, audit logs, read-only access to subscriptions |
| `support` | View and update all support tickets, read-only access to subscriptions |
| `product` | Manage services and plans, read-only access to subscriptions |
| `it_admin` | Full access, including employee/user administration and meters |

## API Endpoints

The base URL is `http://localhost:8083`. Every endpoint except register and login needs an `Authorization: Bearer <token>` header.

<details>
<summary><b>Auth</b> — <code>/api/auth</code></summary>

| Method | Path | Description |
|---|---|---|
| POST | `/api/auth/register` | Register a customer account (public) |
| POST | `/api/auth/login` | Log in and get a JWT (public) |
</details>

<details>
<summary><b>Admin</b> — <code>/api/admin</code> (IT_ADMIN)</summary>

| Method | Path | Description |
|---|---|---|
| POST | `/api/admin/users` | Create an employee account |
| GET | `/api/admin/users` | List users |
| GET | `/api/admin/users/{userId}` | Get user |
| PUT | `/api/admin/users/{userId}/status` | Activate or deactivate a user |
| PUT | `/api/admin/users/{userId}/reset-password` | Reset a user's password |
| POST | `/api/admin/meters` | Create a usage meter |
| POST | `/api/admin/plan-meter-mapping` | Attach a meter to a plan (free units, limit, price per unit) |
</details>

<details>
<summary><b>Catalog</b> — <code>/api/services</code>, <code>/api/plans</code></summary>

| Method | Path | Description |
|---|---|---|
| GET | `/api/services` | List services |
| GET | `/api/services/{id}` | Get service |
| POST | `/api/services` | Create service (PRODUCT, IT_ADMIN) |
| PUT | `/api/services/{id}` | Update service (PRODUCT, IT_ADMIN) |
| DELETE | `/api/services/{id}` | Delete service (PRODUCT, IT_ADMIN) |
| GET | `/api/plans` | List plans |
| GET | `/api/plans/service/{serviceId}` | Plans for a service |
| GET | `/api/plans/{id}` | Get plan |
| POST | `/api/plans` | Create plan (PRODUCT, IT_ADMIN) |
| PUT | `/api/plans/{id}` | Update plan (PRODUCT, IT_ADMIN) |
| DELETE | `/api/plans/{id}` | Delete plan (PRODUCT, IT_ADMIN) |
</details>

<details>
<summary><b>Subscriptions</b> — <code>/api/subscriptions</code></summary>

| Method | Path | Description |
|---|---|---|
| POST | `/api/subscriptions` | Subscribe to a plan (optional coupon) |
| GET | `/api/subscriptions` | List all subscriptions (staff) |
| GET | `/api/subscriptions/customer/{customerId}` | A customer's subscriptions |
| GET | `/api/subscriptions/{id}` | Get subscription |
| PUT | `/api/subscriptions/{id}/upgrade` | Change plan (IT_ADMIN) |
| PUT | `/api/subscriptions/{id}/cancel` | Cancel subscription |
| DELETE | `/api/subscriptions/{id}` | Delete subscription (IT_ADMIN) |
| GET | `/api/subscriptions/{id}/trial-status` | Trial days remaining and per-meter usage |
</details>

<details>
<summary><b>Usage</b> — <code>/api/usage</code></summary>

| Method | Path | Description |
|---|---|---|
| POST | `/api/usage/record` | Record usage (can trigger trial conversion or an overage invoice) |
| GET | `/api/usage/subscription/{subscriptionId}` | Usage history |
| GET | `/api/usage/subscription/{subscriptionId}/latest` | Latest usage record |
| GET | `/api/usage/subscription/{subscriptionId}/summary` | Usage against the limit, with overage |
| GET | `/api/usage/{id}` | Get usage record |
| DELETE | `/api/usage/{id}` | Delete usage record |
| DELETE | `/api/usage/subscription/{subscriptionId}` | Delete all usage for a subscription |
</details>

<details>
<summary><b>Invoices</b> — <code>/api/invoices</code></summary>

| Method | Path | Description |
|---|---|---|
| POST | `/api/invoices/generate` | Generate an invoice for a subscription (duplicate-guarded) |
| GET | `/api/invoices` | List invoices |
| GET | `/api/invoices/customer/{customerId}` | A customer's invoices |
| GET | `/api/invoices/status/{status}` | Filter by status |
| GET | `/api/invoices/{id}` | Get invoice |
| PUT | `/api/invoices/{id}/mark-paid` | Mark as paid |
| PUT | `/api/invoices/{id}/mark-overdue` | Mark as overdue |
| DELETE | `/api/invoices/{id}` | Delete invoice |
</details>

<details>
<summary><b>Payments</b> — <code>/api/payments</code>, <code>/api/payment-methods</code></summary>

| Method | Path | Description |
|---|---|---|
| POST | `/api/payments/order` | Create a Razorpay order for an invoice |
| POST | `/api/payments/verify` | Verify the Razorpay signature and mark the invoice paid |
| POST | `/api/payments` | Record a payment manually (FINANCE, IT_ADMIN) |
| GET | `/api/payments` | List payments |
| GET | `/api/payments/customer/{customerId}` | A customer's payments |
| GET | `/api/payments/invoice/{invoiceId}` | Payments for an invoice |
| GET | `/api/payments/{id}` | Get payment |
| DELETE | `/api/payments/{id}` | Delete payment |
| POST | `/api/payment-methods` | Add a card or UPI method |
| GET | `/api/payment-methods/customer/{customerId}` | A customer's methods |
| GET | `/api/payment-methods/{id}` | Get method |
| PUT | `/api/payment-methods/customer/{customerId}/set-default/{methodId}` | Set the default method |
| DELETE | `/api/payment-methods/{id}` | Remove method |
</details>

<details>
<summary><b>Discounts</b> — <code>/api/discounts</code></summary>

| Method | Path | Description |
|---|---|---|
| POST | `/api/discounts` | Create coupon |
| GET | `/api/discounts` | List coupons |
| GET | `/api/discounts/{id}` | Get coupon |
| GET | `/api/discounts/validate/{code}` | Validate a coupon code (any authenticated user) |
| PUT | `/api/discounts/{id}` | Update coupon |
| PUT | `/api/discounts/{id}/activate` | Activate |
| PUT | `/api/discounts/{id}/deactivate` | Deactivate |
| DELETE | `/api/discounts/{id}` | Delete |
</details>

<details>
<summary><b>Customers and Users</b> — <code>/api/customers</code>, <code>/api/users</code></summary>

| Method | Path | Description |
|---|---|---|
| POST | `/api/customers` | Create customer |
| GET | `/api/customers` | List customers |
| GET | `/api/customers/{id}` | Get customer |
| GET | `/api/customers/email/{email}` | Find by email |
| GET | `/api/customers/search?keyword=` | Search customers |
| PUT | `/api/customers/{id}` | Update customer |
| DELETE | `/api/customers/{id}` | Delete customer |
| GET | `/api/customers/me` | Current customer's profile |
| PUT | `/api/customers/me` | Update own profile |
| POST | `/api/users` | Create user |
| GET | `/api/users` | List users |
| GET | `/api/users/{id}` | Get user |
| GET | `/api/users/email/{email}` | Find by email |
| PUT | `/api/users/{id}` | Update user |
| PUT | `/api/users/{id}/activate` | Activate user |
| PUT | `/api/users/{id}/deactivate` | Deactivate user |
| DELETE | `/api/users/{id}` | Delete user |
</details>

<details>
<summary><b>Support, Dashboard, Reports, Audit</b></summary>

| Method | Path | Description |
|---|---|---|
| POST | `/api/support/tickets` | Raise a ticket (CUSTOMER) |
| GET | `/api/support/tickets` | List all tickets (SUPPORT, IT_ADMIN) |
| GET | `/api/support/tickets/my` | Own tickets (CUSTOMER) |
| GET | `/api/support/tickets/{id}` | Get ticket |
| PUT | `/api/support/tickets/{id}/status` | Update ticket status (SUPPORT, IT_ADMIN) |
| GET | `/api/dashboard` | MRR, ARR, revenue and counts (FINANCE, IT_ADMIN) |
| GET | `/api/reports/summary` | Summary report (FINANCE, IT_ADMIN) |
| POST | `/api/audit-logs` | Create audit entry |
| GET | `/api/audit-logs` | List audit logs |
| GET | `/api/audit-logs/user/{userId}` | Logs for a user |
| GET | `/api/audit-logs/{id}` | Get log |
| DELETE | `/api/audit-logs/{id}` | Delete log |
</details>

## Getting Started

### Prerequisites

- JDK 21
- Maven 3.9+ (or the included `mvnw` wrapper)
- MySQL 8 running locally
- *(Optional)* a Razorpay **test-mode** account for checkout

### 1. Clone

```bash
git clone https://github.com/Sarfarajzkhan/subscription_billing_system.git
cd subscription_billing_system/backend
```

### 2. Create the database

```sql
CREATE DATABASE subscription_billing_db;
```

Hibernate creates the tables on first start (`spring.jpa.hibernate.ddl-auto=update`).

### 3. Configure

The configuration file is `backend/subscription-main/src/main/resources/application.properties`. Set these keys for your environment. Spring Boot's relaxed binding also lets you override any of them with environment variables, for example `SPRING_DATASOURCE_PASSWORD`.

| Key | Purpose |
|---|---|
| `spring.datasource.url` | JDBC URL (default `jdbc:mysql://localhost:3306/subscription_billing_db`) |
| `spring.datasource.username` / `spring.datasource.password` | MySQL credentials |
| `server.port` | HTTP port (default `8083`) |
| `jwt.secret` | HMAC signing key for JWTs. Use your own long random value. |
| `jwt.expiration` | Token lifetime in ms (default `86400000` = 24h) |
| `razorpay.key.id` / `razorpay.key.secret` | Razorpay test keys. Can be read from the `RAZORPAY_KEY_ID` / `RAZORPAY_KEY_SECRET` environment variables. |

Example:

```bash
export SPRING_DATASOURCE_USERNAME=<db-user>
export SPRING_DATASOURCE_PASSWORD=<db-password>
export JWT_SECRET=<long-random-string>
export RAZORPAY_KEY_ID=<rzp_test_...>
export RAZORPAY_KEY_SECRET=<your-test-secret>
```

> Keep real secrets out of version control. Use environment variables or an untracked profile file such as `application-local.properties`.

### 4. Run

```bash
# from backend/
mvn clean install
mvn -pl subscription-main spring-boot:run
```

The API starts on `http://localhost:8083`.

### 5. Try it

```bash
# Register a customer
curl -X POST http://localhost:8083/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"jane@example.com","password":"<password>","firstName":"Jane","lastName":"Doe","phone":"9999999999","companyName":"Acme"}'

# Log in and copy the token from the response
curl -X POST http://localhost:8083/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"jane@example.com","password":"<password>"}'

# Call a protected endpoint
curl http://localhost:8083/api/plans -H "Authorization: Bearer <token>"
```

See the request DTOs in `subscription-api/.../wrapper/request/` for the exact payload fields.

## Build and Test

```bash
mvn clean package          # build all modules
mvn test                   # run tests
java -jar subscription-main/target/subscription-main-1.0.0.jar
```

> There are no automated tests in the repository yet. See [Future Improvements](#future-improvements).

## Future Improvements

- Add unit tests (services, invoice math, trial conversion) and integration tests (Testcontainers MySQL, MockMvc security rules).
- Move secrets to environment variables or a secrets manager, and remove the defaults from `application.properties`.
- Add a global `@ControllerAdvice` with typed exceptions instead of generic `RuntimeException`.
- Use Flyway or Liquibase migrations instead of `ddl-auto=update`, and add seed data for roles and a demo catalog.
- Add OpenAPI/Swagger documentation (springdoc).
- Handle Razorpay webhooks for asynchronous payment confirmation, and send email notifications for invoices and trial expiry.
- Make the tax rate configurable instead of the hard-coded 18%, and support proration on plan upgrades.
- Add Docker / docker-compose for one-command local setup, and a CI pipeline (GitHub Actions).
- Publish the Angular frontend (`ui/`) alongside the API.
