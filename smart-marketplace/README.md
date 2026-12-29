# Smart Multi-Vendor Marketplace — Phase 1

Squelette du projet : Spring Boot 3.3 (Java 21) + React 18 / Vite / TypeScript / Tailwind + MySQL 8.

## Prérequis
JDK 21, Maven 3.9+, Node.js 20+ (pour Vite uniquement), MySQL 8+.

## 1. Base de données (PowerShell)
```powershell
mysql -u root -p -e "CREATE DATABASE marketplace CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
cmd /c "mysql -u root -p marketplace < database\schema.sql"
```

## 2. Backend
```powershell
cd backend
$env:DB_USERNAME="root"
$env:DB_PASSWORD="votre_mot_de_passe"
$env:JWT_SECRET="une-longue-chaine-aleatoire-de-32-caracteres-minimum"
mvn clean test
mvn spring-boot:run
```
Vérification : http://localhost:8080/api/health → `{"status":"UP",...}`

## 3. Frontend
```powershell
cd frontend
Copy-Item .env.example .env
npm install
npm run dev
```
Ouvrir http://localhost:5173 : la page doit afficher « API : UP ».

## API du panier (Phase 1)
Toutes les routes requièrent un JWT de rôle `CUSTOMER`.

| Méthode | Route | Description |
|---|---|---|
| `GET` | `/api/cart` | Consulter le panier |
| `POST` | `/api/cart/items` | Ajouter un produit avec `{ "productId": 1, "quantity": 2 }` |
| `PUT` | `/api/cart/items/{productId}` | Modifier la quantité |
| `DELETE` | `/api/cart/items/{productId}` | Retirer un produit |
| `DELETE` | `/api/cart` | Vider le panier |

Le serveur vérifie l’état actif du produit et la quantité disponible avant chaque ajout ou modification.

## Espace vendeur
Un vendeur s’inscrit avec le rôle `SELLER` et un nom de boutique, puis se connecte pour accéder à `/seller`.
Le tableau de bord affiche ses produits, ses ventes confirmées et ses commissions. Il peut publier un produit avec son stock initial et retirer ses propres produits du catalogue.

| Méthode | Route | Description |
|---|---|---|
| `GET` | `/api/seller/dashboard` | Statistiques et dernières ventes du vendeur connecté |
| `GET` | `/api/seller/products` | Produits du vendeur connecté |
| `POST` | `/api/seller/products` | Ajouter un produit |
| `DELETE` | `/api/seller/products/{id}` | Retirer un de ses produits |

## Documentation
- `docs/ARCHITECTURE.md` — architecture globale
- `docs/ER-DIAGRAM.md` — diagramme ER (Mermaid)
- `docs/ROADMAP.md` — feuille de route et critères de validation
- `database/schema.sql` — schéma transactionnel MySQL

Prochaine étape : valider la Phase 1, puis passer à la Phase 2.
