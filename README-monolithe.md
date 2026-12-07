# miniERP - Small Business ERP Lite

**Streamline Your Business Operations with Ease.**

miniERP is a modern, full-stack Enterprise Resource Planning (ERP) application designed specifically for small businesses. Built with the robust power of **Spring Boot** and the dynamic interactivity of **Angular**, it provides a seamless experience for managing inventory, sales, purchases, and users—all in one place.

Whether you're a retail shop, a small warehouse, or a growing startup, miniERP helps you move away from spreadsheets and into a centralized system that scales with you.

![Java](https://img.shields.io/badge/Java-21-orange.svg)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.12-green.svg)
![Angular](https://img.shields.io/badge/Angular-17+-red.svg)

## 📋 Table of Contents

- [Features](#features)
- [Tech Stack](#tech-stack)
- [Prerequisites](#prerequisites)
- [Installation & Setup](#installation--setup)
- [Running the Application](#running-the-application)
- [Project Structure](#project-structure)
- [API Documentation](#api-documentation)
- [Troubleshooting](#troubleshooting)

---

## ✨ Features

miniERP comes packed with essential modules to run your business efficiently:

### 🏢 Core Modules

- **📦 Inventory Management**
  - Track product stock levels in real-time.
  - Manage product details (SKU, price, description).
  - Low stock alerts (planned).

- **💰 Sales Management**
  - Create and track sales orders.
  - View sales history and revenue reports.
  - Generate invoices for customers.

- **🛒 Purchase Management**
  - Manage suppliers and purchase orders.
  - Track incoming stock and costs.

- **👥 User Management**
  - **Role-Based Access Control (RBAC)**: Secure access for Admins and Employees.
  - **Admin**: Full access to all modules and system settings.
  - **Employee**: Restricted access to specific operational modules.

### 🔐 Security & Architecture

- **JWT Authentication**: Stateless, secure login and registration system.
- **Route Guards**: Protects frontend routes based on user roles.
- **Clean Architecture**: Backend follows domain-driven design principles for maintainability.
- **Modern UI**: Built with Angular 17+ using glassmorphism design trends for a premium look and feel.
- **Responsive Design**: Works seamlessly on desktops, tablets, and mobile devices.

---

## 🛠️ Tech Stack

### Backend

- **Java 21 LTS**
- **Spring Boot 3.2.12**
- **Spring Security** - JWT Authentication
- **Spring Data JPA** - Database ORM
- **PostgreSQL** - Database
- **Maven** - Build tool
- **Lombok** - Reduce boilerplate code
- **Spring Dotenv** - Environment variable management

### Frontend

- **Angular 17+**
- **TypeScript 5.x**
- **RxJS** - Reactive programming
- **CSS3** - Modern styling with gradients and animations

---

## 📦 Prerequisites

Before you begin, ensure you have the following installed on your machine:

### Required Software

1. **Java Development Kit (JDK) 21**
   - Download: [Adoptium Temurin](https://adoptium.net/temurin/releases/)
   - Verify: `java -version`

2. **Node.js (v18 or higher) and npm**
   - Download: [Node.js](https://nodejs.org/)
   - Verify: `node -v` & `npm -v`

3. **PostgreSQL 15+**
   - Download: [PostgreSQL](https://www.postgresql.org/download/)
   - Default credentials: `postgres` / `postgres` (or as configured)

4. **Maven 3.6+** (or use the included Maven wrapper)
   - Verify: `mvn -v`

5. **Git**
   - Download: [Git](https://git-scm.com/downloads)

---

## 🚀 Installation & Setup

### Step 1: Clone the Repository

```bash
git clone https://github.com/xAminxxx/miniERP.git
cd miniERP
```

### Step 2: Database Setup

1. **Start PostgreSQL Service**
2. **Create Database**:
   ```bash
   psql -U postgres
   ```
   ```sql
   CREATE DATABASE erp_lite;
   \q
   ```
3. **Configure Environment Variables**:

   **Backend:**
   ```bash
   cd backend
   cp .env.example .env
   ```
   Edit `.env` with your DB credentials.

   **Frontend:**
   ```bash
   cd ../frontend
   cp .env.example .env
   ```

### Step 3: Backend Setup

```bash
cd ../backend
mvn clean install
```

### Step 4: Frontend Setup

```bash
cd ../frontend
npm install
```

---

## ▶️ Running the Application

### Start Backend (Spring Boot)

```bash
cd backend
mvn spring-boot:run
# OR using wrapper
./mvnw spring-boot:run
```

**Backend URL:** http://localhost:8080

### Start Frontend (Angular)

```bash
cd frontend
npm start
```

**Frontend URL:** http://localhost:4200

---

## 🎯 Using the Application

1. **Open Browser**: http://localhost:4200
2. **Register**: Create a new account (Admin/Employee).
3. **Login**: Access the dashboard.

---

## 🏗️ Architecture

miniERP follows industry-standard architectural patterns to ensure scalability, maintainability, and testability.

### 🔙 Backend Architecture (Clean Architecture)

The backend is built with **Spring Boot** and follows **Clean Architecture** principles, separating concerns into distinct layers:

- **Domain Layer** (`src/main/java/com/app/erp/domain`)
  - Contains the core business entities (e.g., `Product`, `Sale`, `User`).
  - Pure Java objects with no framework dependencies.

- **UseCase Layer** (`src/main/java/com/app/erp/usecase`)
  - Contains application specific business rules.
  - Orchestrates the flow of data to and from the entities.

- **Adapter Layer** (`src/main/java/com/app/erp/adapter`)
  - **Controller**: Handles incoming HTTP requests (`rest` package).
  - **Repository**: Implements persistence interfaces defined in the use case layer (`repository` package).

- **Infrastructure Layer** (`src/main/java/com/app/erp/infrastructure`)
  - Contains frameworks and tools configurations (e.g., Security config, Database config).

### 🎨 Frontend Architecture (Modular Angular)

The frontend is a **Single Page Application (SPA)** built with **Angular 17+**, structured using a **Modular Architecture**:

- **Core Module** (`src/app/core`)
  - Singleton services (e.g., `AuthService`, `ApiService`).
  - Interceptors and Guards (e.g., `AuthGuard`).
  - Loaded once in the `AppModule`.

- **Shared Module** (`src/app/shared`)
  - Reusable components (e.g., `Header`, `Sidebar`, UI Cards).
  - Shared Pipes and Directives.
  - Imported by Feature Modules.

- **Feature Modules** (Lazy Loaded)
  - **Auth**: Login and Registration.
  - **Dashboard**: Main overview and charts.
  - **Inventory**: Product management.
  - **Sales**: Orders, history, and invoicing.
  - **Purchases**: Supplier and purchase order management.
  - **Users**: Admin user management.

### 📂 Directory Structure Overview

```
miniERP/
├── backend/
│   ├── src/main/java/com/app/erp/
│   │   ├── adapter/         # Web & Persistence adapters
│   │   ├── config/          # Spring configurations
│   │   ├── domain/          # Core entities
│   │   ├── infrastructure/  # External implementations
│   │   └── usecase/         # Business logic services
│   └── pom.xml
│
├── frontend/
│   ├── src/app/
│   │   ├── core/            # Singleton services & guards
│   │   ├── shared/          # Reusable UI components
│   │   ├── auth/            # Authentication feature
│   │   ├── dashboard/       # Dashboard feature
│   │   ├── inventory/       # Inventory feature
│   │   ├── sales/           # Sales feature
│   │   └── ...              # Other feature modules
│   └── package.json
└── README.md
```

---

## 🔌 API Documentation

### Authentication

- **Register**: `POST /api/auth/register`
- **Login**: `POST /api/auth/login`

### Protected Endpoints

Include `Authorization: Bearer <token>` header.

---

## 🤝 Contributing

1. Fork the repo
2. Create feature branch (`git checkout -b feature/amazing-feature`)
3. Commit changes (`git commit -m 'Add feature'`)
4. Push to branch (`git push origin feature/amazing-feature`)
5. Open Pull Request

---

**Happy Coding! 🚀**
