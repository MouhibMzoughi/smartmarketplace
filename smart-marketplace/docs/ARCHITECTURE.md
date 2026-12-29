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

## État réel de l'intégration BI
- Le diagramme ETL → entrepôt → Power BI ci-dessus décrit la cible d'architecture. Aucun pipeline ETL, workspace Power BI, jeu de données, rapport ou secret de connexion n'est versionné dans ce dépôt.
- La migration `V2026122902__product_sales_analytics_fact_view.sql` expose la vue MySQL `vw_product_sales_fact` comme source de faits pour le pipeline BI prévu. Elle conserve le prix unitaire au moment de l'achat (`unit_price_at_purchase`) et distingue les ventes réussies des commandes annulées ou remboursées.
- Le pipeline vers l'entrepôt devra retraiter les commandes dont le statut de paiement évolue, ou effectuer un rafraîchissement complet : le statut peut changer après la date de création de la commande.
- La vue prépare les données pour l'ETL existant s'il est déployé hors dépôt ; elle ne configure pas une connexion directe de Power BI à la base transactionnelle. Le workspace, les identifiants en lecture seule, le modèle et la planification de rafraîchissement restent à fournir/configurer dans l'environnement Power BI.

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
