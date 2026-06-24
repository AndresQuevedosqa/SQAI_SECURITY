# Script PowerShell para exportar variables y ejecutar Liquibase
$env:SPRING_DATASOURCE_URL="jdbc:mysql://mysql-dev.sqasa.co:3306/sqai_db"
$env:SPRING_DATASOURCE_USERNAME="sqai_user"
$env:SPRING_DATASOURCE_PASSWORD="devpassword"
$env:SPRING_JPA_HIBERNATE_DDL_AUTO="validate"
$env:SPRING_JPA_PROPERTIES_HIBERNATE_DIALECT="org.hibernate.dialect.MySQL8Dialect"
$env:SPRING_LIQUIBASE_LABEL_FILTER="prod"

mvn liquibase:update
