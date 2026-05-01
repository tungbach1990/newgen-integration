# Integration SQL initialization

This service is greenfield and uses manual SQL initialization.

## Files
1. `001_schema.sql`

## Apply on empty DB
```bash
psql "postgresql://postgres:postgres@localhost:5432/postgres" -f src/main/resources/db/001_schema.sql
```

## Notes
- Keep `spring.jpa.hibernate.ddl-auto=validate`.
- Do not use compatibility tables from old auth/provider schemas.
- Target schema: `newgen_integration`.
- Partner configs are DB-only in `integration_connections` (provider/vendor + operation).
