# Enchères Pokémon

Projet J2E (M1 Informatique, 2026-2027) : site de jeu d'enchères de Pokémon, payé en Limcoins.

```
React :5173 --GraphQL--> Passerelle :8080 --REST--> Catalogue    :8081 --> PokeAPI
                                          --REST--> Encheres     :8082
                                          --REST--> Utilisateurs :8083
```

## Lancer l'application

Il faut Java 21 et Node.js 22. La première fois, lancer `npm install` dans le dossier `react/`. Sous Windows, remplacer `./gradlew` par `gradlew.bat`.
Ouvrir un terminal par commande, et commencer par la base de données :

| Commande | Rôle | Adresse |
|---|---|---|
| `./gradlew startH2` | serveur H2 | console : http://localhost:8090 |
| `./gradlew :catalogue:quarkusDev -Ddebug=5005` | service Catalogue | http://localhost:8081/q/swagger-ui |
| `./gradlew :encheres:quarkusDev -Ddebug=5006` | service Enchères | http://localhost:8082/q/swagger-ui |
| `./gradlew :utilisateurs:quarkusDev -Ddebug=5007` | service Utilisateurs | http://localhost:8083/q/swagger-ui |
| `./gradlew :passerelle:quarkusDev -Ddebug=5008` | passerelle GraphQL | http://localhost:8080/q/graphql-ui |
| `npm run dev` (dans `react/`) | site React | http://localhost:5173 |

Console H2 : URL `jdbc:h2:tcp://localhost:9092/./encheres` (ou `catalogue`, `utilisateurs`), utilisateur `sa`, mot de passe `sa`.
Les bases sont des fichiers du dossier `donnees/`. Pour repartir de zéro, arrêter H2 et supprimer ce dossier.

## Tests

`./gradlew test` : les tests utilisent une base H2 en mémoire, aucun serveur n'est nécessaire.

## Dossiers

- `contrats/` : contrats OpenAPI fournis avec le sujet (référence, non modifiés)
- `<service>/src/main/resources/META-INF/openapi.yaml` : contrat complet de chaque service

## Problème connu

Après l'ajout des premières classes dans un module encore vide, Gradle peut garder un ancien résultat : le service démarre mais répond 404 partout.
Il suffit de lancer une fois `./gradlew clean build`.
