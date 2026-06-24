# Backup manual seguro antes de cambios críticos

## 1. Backup de la base de datos MySQL (docker)

### Opción A: Desde host (recomendado)


```powershell
# PowerShell: Dump completo de la base de datos actual (ajusta ruta si es necesario)
$fecha = Get-Date -Format "yyyyMMdd_HHmmss"
docker exec mysql-kh mysqldump -uadmin -pColombia2025* db_testing_kh > "backup_db_testing_kh_$fecha.sql"
```

> **Nota:** Si aparece el error `PROCESS privilege`, el backup contiene datos y estructura pero no tablespaces. Para backup completo, otorga el privilegio PROCESS al usuario admin:
> 
> ```sql
> GRANT PROCESS ON *.* TO 'admin'@'%';
> FLUSH PRIVILEGES;
> ```

### Opción B: Desde contenedor interactivo

```bash
docker exec -it mysql-kh bash
mysqldump -uadmin -pColombia2025* db_testing_kh > /tmp/backup_db_testing_kh.sql
exit
# Luego copiar el archivo al host
docker cp mysql-kh:/tmp/backup_db_testing_kh.sql ./backup_db_testing_kh_$(date +%Y%m%d_%H%M%S).sql
```

## 2. Backup de archivos y código

```bash
git add .
git commit -m "backup antes de revertir test_automation_id -> test_case_id"
git branch backup-pre-revert-$(date +%Y%m%d_%H%M%S)
```

## 3. Validar backup

- Verifica que el archivo SQL no esté vacío y que el commit esté en el historial.
- Guarda el archivo de backup en un lugar seguro (fuera del repo si es posible).

---

**IMPORTANTE:** Realiza este backup antes de ejecutar cualquier migración, revert o cambio masivo en modelos/código.
