# Architecture globale

```mermaid
flowchart LR
  subgraph Client
    R[React + Vite + TS]
    GTM[GTM / GA4 / Meta Pixel]
  end
  API[Spring Boot REST API<br/>JWT + RBAC]
  DB[(MySQL 8 transactionnel)]
  PAY[Fournisseur de paiement]
  GA[GA4 Data API / BigQuery]
  ADS[Google Ads / Meta Ads]
  ETL[ETL planifié]
  DW[(Data Warehouse - schéma dwh)]
  PBI[Power BI]

  R -- REST/JSON --> API
  R --> GTM
  API --> DB
  API <-- webhooks --> PAY
  DB --> ETL
  GA --> ETL
  ADS --> ETL
  ETL --> DW --> PBI
```

## Principes clés
- Spring Boot est la source de vérité : commandes et paiements sont validés côté serveur (webhooks du prestataire). Un événement GA4 `purchase` n'est jamais une preuve de paiement.
- Architecture en couches : controller → service → repository → entity, avec DTO + mapper.
- Sécurité : JWT stateless, BCrypt, RBAC (ADMIN, SELLER, CUSTOMER), CORS strict, rate limiting, validation des uploads.
- BI : le warehouse est alimenté par ETL depuis MySQL, GA4 et les plateformes publicitaires ; Power BI lit uniquement le warehouse.
- Secrets uniquement via variables d'environnement.

## Structure
```
smart-marketplace/
├── backend/     Spring Boot (com.marketplace.*)
├── frontend/    React + Vite + TS + Tailwind
├── database/    schema.sql (+ dwh.sql en Phase 5)
├── etl/         pipelines (Phase 5)
├── powerbi/     modèle / mesures DAX (Phase 6)
└── docs/
```
