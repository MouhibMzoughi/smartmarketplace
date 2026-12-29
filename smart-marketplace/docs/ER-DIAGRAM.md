# Diagramme ER

```mermaid
erDiagram
  USERS ||--o| SELLER_PROFILES : "possède"
  USERS ||--o{ ORDERS : "passe"
  USERS ||--o{ REVIEWS : "écrit"
  USERS ||--o| CARTS : "a"
  USERS ||--o{ WISHLIST_ITEMS : "ajoute"
  USERS ||--o{ NOTIFICATIONS : "reçoit"
  SELLER_PROFILES ||--o{ PRODUCTS : "vend"
  CATEGORIES ||--o{ PRODUCTS : "classe"
  CATEGORIES ||--o{ CATEGORIES : "parent"
  PRODUCTS ||--|| INVENTORY : "stock"
  PRODUCTS ||--o{ CART_ITEMS : ""
  CARTS ||--o{ CART_ITEMS : ""
  PRODUCTS ||--o{ WISHLIST_ITEMS : ""
  PRODUCTS ||--o{ REVIEWS : ""
  ORDERS ||--|{ ORDER_ITEMS : "contient"
  PRODUCTS ||--o{ ORDER_ITEMS : ""
  ORDERS ||--o{ PAYMENTS : "réglé par"
  ORDER_ITEMS ||--o| COMMISSIONS : "génère"
  SELLER_PROFILES ||--o{ COMMISSIONS : "doit"
```
