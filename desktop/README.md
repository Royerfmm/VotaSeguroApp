# desktop

Desktop app for polling station officers, built with Java 21 and JavaFX (MVC). It signs in the officer, verifies
the identity of each voter and is the entry point for casting votes.

## Configuration

| Variable             | Description          |
|----------------------|----------------------|
| `VOTASEGURO_API_URL` | API gateway base URL |

## Run and test

```bash
./mvnw javafx:run
./mvnw test
./mvnw package
```
