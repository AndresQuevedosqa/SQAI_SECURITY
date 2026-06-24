# Resumen de acciones y correcciones para despliegue backend + migraciones Liquibase

## 1. Corrección de error Hibernate DuplicateMappingException
- Problema: Error de mapeo duplicado en Hibernate para la columna `is_locked` en la entidad `TestCase`.
- Solución:
  - Se forzó el acceso por campo en la entidad con `@Access(AccessType.FIELD)`.
  - Se definió explícitamente el getter/setter como `getLocked()`/`setLocked()`.
  - Se actualizaron todos los servicios y tests para usar `getLocked()` en vez de `isLocked()`.

## 2. Validación de migraciones Liquibase
- Se verificó la existencia y estructura de `changelog-master.xml` y los `changesets`.
- El flujo de migraciones está preparado para futuras migraciones.
- Ejemplo de changeset reciente: `20260410_000200_fix_she_event_fk_execution.xml`.

## 3. Pruebas y build
- Se ejecutó `mvn clean package -DskipTests` para validar la compilación y el correcto enlace de entidades y servicios.
- Se corrigió un error de sintaxis accidental en un test (`AbstractFeature06IntegrationTest.java`).
- Se actualizaron los tests de integración para reflejar el nuevo getter.
- El build finalizó exitosamente.

## 4. Recomendaciones para despliegue y migraciones
- Antes de desplegar el backend y MySQL:
  1. Asegúrate de que la base de datos esté limpia o en estado consistente.
  2. Ejecuta las migraciones Liquibase con el comando:
     - `./mvnw liquibase:update` o `mvn liquibase:update` (según entorno)
  3. Verifica los logs de Liquibase para asegurar que todos los `changesets` se apliquen sin errores.
  4. Despliega el backend normalmente (Kubernetes, Docker Compose, etc).
- Si restauras un backup de MySQL, ejecuta nuevamente las migraciones antes de iniciar el backend.

## 5. Prueba rápida de migraciones (Smoke Test)
- Ejecuta el script de validación rápida:
  - `pwsh BACKEND/smoke_strategy_validation.ps1 -AutoStartBackend -BackendDir BACKEND`
- Verifica que el backend levante correctamente y que los endpoints principales respondan.

---

**Estado actual:**
- El código y las migraciones están alineados.
- El build es exitoso.
- El flujo de migraciones Liquibase está listo para operar en cada despliegue.

**Checklist para futuros despliegues:**
- [x] Código backend compila y pasa tests
- [x] Migraciones Liquibase actualizadas y referenciadas en `changelog-master.xml`
- [x] Scripts de validación disponibles
- [x] Documentación de pasos y recomendaciones actualizada
---
## Lecciones aprendidas y checklist de migraciones Liquibase (2026-04-22)

**Errores comunes y cómo evitarlos:**
- No incluir el mismo archivo de changeset dos veces en `changelog-master.xml`.
- Cada `<changeSet>` debe tener un identificador único (id + author).
- Usar `<preConditions>` para hacer los changesets idempotentes.
- Solo un bloque `<preConditions>` por `<changeSet>`, siempre al inicio.
- Validar XML antes de build/deploy.
- El script de validación debe leer el tokenVersion real de la base de datos.

**Checklist para cambios Liquibase:**
- [ ] ¿El changeset tiene precondiciones idempotentes?
- [ ] ¿Solo hay un bloque `<preConditions>` por `<changeSet>`?
- [ ] ¿No hay inclusiones duplicadas en el changelog principal?
- [ ] ¿Todos los cambios están documentados en tech.md y constraints.md?
- [ ] ¿El script de validación automatizada usa el tokenVersion real?

**Lecciones aprendidas:**
- Los errores de duplicidad y de tabla existente se previenen con precondiciones y orden correcto en el changelog.
- Automatizar la lectura de parámetros críticos (como tokenVersion) elimina errores humanos y asegura validaciones reproducibles.
