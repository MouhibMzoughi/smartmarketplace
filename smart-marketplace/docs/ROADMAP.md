# Feuille de route

| Phase | Contenu | Critère de validation |
|---|---|---|
| 1 | Init React + Spring Boot, Maven, MySQL, REST | `/api/health` OK, page React « API : UP », `mvn test` vert |
| 2 | Auth JWT, RBAC, users, sellers, produits, catégories | Inscription/login, accès par rôle, CRUD produits testés |
| 3 | Panier, commandes, stock, paiements (webhooks) | Commande payée uniquement après webhook validé |
| 4 | GTM + GA4 (événements e-commerce) | Événements visibles dans GA4 DebugView |
| 5 | ETL + Data Warehouse | Tables dwh alimentées, CA MySQL = CA warehouse |
| 6 | Power BI : 4 dashboards | Mesures DAX validées vs SQL |
| 7 | Tests, sécurité, optimisation, déploiement | Tests d'intégration, scan dépendances, déploiement |
