# Ejecución de migraciones Liquibase con Maven y variables de entorno (PowerShell)

## Recomendación
Para evitar problemas de interpretación de caracteres especiales (como `&`) en PowerShell y mejorar la seguridad y portabilidad, usa variables de entorno para pasar los parámetros de conexión a Liquibase.

## Configuración en pom.xml
El plugin `liquibase-maven-plugin` debe tener la siguiente configuración:

```xml
<plugin>
  <groupId>org.liquibase</groupId>
  <artifactId>liquibase-maven-plugin</artifactId>
  <version>4.20.0</version>
  <configuration>
    <changeLogFile>src/main/resources/db/changelog/changelog-master.xml</changeLogFile>
    <url>${env.LIQUIBASE_URL}</url>
    <username>${env.LIQUIBASE_USERNAME}</username>
    <password>${env.LIQUIBASE_PASSWORD}</password>
    <driver>com.mysql.cj.jdbc.Driver</driver>
  </configuration>
</plugin>
```

## Ejecución en PowerShell

1. Define las variables de entorno:

```powershell
$env:LIQUIBASE_URL="jdbc:mysql://localhost:3306/db_testing_kh?useSSL=false&allowPublicKeyRetrieval=true"
$env:LIQUIBASE_USERNAME="admin"
$env:LIQUIBASE_PASSWORD="Colombia2025*"
```

2. Cambia al directorio del backend y ejecuta la migración:

```powershell
cd BACKEND
mvn liquibase:update
```

## Ventajas
- Evita problemas con caracteres especiales en la línea de comandos.
- Es seguro y portable (funciona igual en CI/CD, Bash, CMD, PowerShell).
- Permite mantener credenciales fuera del código fuente.

---

> **Tip:** Puedes agregar este bloque a tu documentación interna o README para que cualquier desarrollador pueda ejecutar migraciones de forma robusta y segura.
