package com.kraken.enums;

import io.cucumber.java.bs.A;
import io.cucumber.java.lu.a;

public enum Permission {
    // CASOS DE PRUEBA RECOMENDADOS
    TEST_CASES_RECOMMENDED_INDEX("Ver casos de prueba recomendados"),
    TEST_CASES_RECOMMENDED_EDIT("Editar casos de prueba recomendados"),
    TEST_CASES_RECOMMENDED_DELETE("Eliminar casos de prueba recomendados"),
    TEST_CASES_RECOMMENDED_SYNC("Sincronizar casos de prueba"),
    TEST_CASES_RECOMMENDED_APPROVE("Aprobar casos de prueba recomendados"),
    TEST_CASES_RECOMMENDED_AUDIT("Auditoría de casos de prueba"),
    TEST_CASES_RECOMMENDED_FILTER("Filtrar casos de prueba recomendados"),
    
    // GENERADOR CASOS DE PRUEBA
    TEST_CASE_GENERATOR_SUGGEST_PROMPT("Sugerir prompt para generación de casos"),
    TEST_CASE_GENERATOR_PROCESS("Procesar casos de prueba"),
    TEST_CASE_GENERATOR_RECOMMEND("Recomendar casos de prueba"),
    TEST_CASE_GENERATOR_ACCEPT("Aceptar casos de prueba generados"),
    TEST_CASE_GENERATOR_EDIT("Editar casos de prueba generados"),
    TEST_CASE_GENERATOR_COPY("Copiar casos de prueba"),
    TEST_CASE_GENERATOR_FINALIZE("Finalizar casos de prueba"),
    TEST_CASE_GENERATOR_DELETE("Eliminar casos de prueba generados"),
    TEST_CASE_GENERATOR_AUDIT("Auditoría de generación de casos"),
    TEST_CASE_GENERATOR_PRIORIZATION("Priorización de casos de prueba"),
    TEST_CASE_GENERATOR_SIMILITUDE("Similitud de casos de prueba"),
    
    // REPORTES CALIDAD
    QUALITY_REPORTS_GENERATE("Generar reportes de calidad"),
    QUALITY_REPORTS_INDEX("Ver reportes de calidad"),
    
    // AUDITORÍA
    AUDIT_INDEX("Ver auditoría"),
    
    // DISEÑO DE CASOS DE PRUEBA
    TEST_CASE_DESIGN_INDEX("Ver diseño de casos de prueba"),

    // ESTRATEGIAS DE PRUEBA
    STRATEGY_GENERATE("Generar estrategia de prueba"),
    STRATEGY_READ("Ver estrategia de prueba"),
    STRATEGY_EDIT("Editar estrategia de prueba"),
    STRATEGY_APPROVE("Aprobar estrategia de prueba"),
    STRATEGY_COMMENT("Comentar estrategia de prueba"),
    STRATEGY_EXPORT("Exportar estrategia de prueba"),
    
    // REPORTES EFECTIVIDAD
    EFFECTIVENESS_REPORTS_GENERATE("Generar reportes de efectividad"),
    EFFECTIVENESS_REPORTS_INDEX("Ver reportes de efectividad"),
    
    // PROMPTS
    PROMPTS_INDEX("Ver prompts"),
    PROMPTS_CREATE("Crear prompts"),
    PROMPTS_EDIT("Editar prompts"),
    PROMPTS_DELETE("Eliminar prompts"),
    PROMPTS_SHARE("Compartir prompts"),
    PROMPTS_APPROVE("Aprobar prompts"),
    PROMPTS_DISAPPROVE("Desaprobar prompts"),
    PROMPTS_MASTER("Master prompts"),
    
    // ROLES Y PERMISOS
    ROLES_INDEX("Ver roles"),
    ROLES_CREATE("Crear roles"),
    ROLES_EDIT("Editar roles"),
    ROLES_DELETE("Eliminar roles"),
    ROLES_INDEX_PERMISSIONS("Ver permisos de roles"),
    
    // AI-PROVIDERS
    AI_PROVIDERS_INDEX("Ver proveedores IA"),
    AI_PROVIDERS_VIEW("Ver detalles de proveedores IA"),
    AI_PROVIDERS_EDIT("Editar proveedores IA"),
    AI_PROVIDERS_CREATE("Crear proveedores IA"),
    
    // USUARIOS
    USERS_INDEX("Ver usuarios"),
    USERS_CREATE("Crear usuarios"),
    USERS_EDIT("Editar usuarios"),
    USERS_DELETE("Eliminar usuarios"),
    USER_READ("Leer usuario"),
    USER_WRITE("Escribir usuario"),
    USER_ORGANIZATION_ASSIGN("Asignar organización a usuario"),
    USER_ORGANIZATION_SYNC("Sincronizar organizaciones de usuario"),
    USER_ORGANIZATION_DEFAULT("Establecer organización predeterminada de usuario"),
    USER_ORGANIZATION_DELETE("Eliminar organización de usuario"),
    USER_ORGANIZATION_GET("Ver organización del usuario"),
    USER_APPLICATION_DEFAULT("Aplicar configuración por defecto al usuario"),
    USER_ROLE_ASSIGN("Asignar rol a usuario"),
    USER_ROLE_REMOVE("Remover rol de usuario"),
    
    // ORGANIZACIONES
    ORGANIZATIONS_INDEX("Ver organizaciones"),
    MANAGEMENT_ORGANIZATIONS("Gestión de organizaciones"),
    
    // LOGS
    LOGS_INDEX("Ver logs del sistema"),
    
    // BIBLIOTECA OBJETOS
    OBJECT_LIBRARY_INDEX("Ver biblioteca de objetos"),
    OBJECT_LIBRARY_CREATE("Crear objetos en biblioteca"),
    OBJECT_LIBRARY_EDIT("Editar objetos de biblioteca"),
    OBJECT_LIBRARY_DELETE("Eliminar objetos de biblioteca"),
    
    // AUTOMATIZACIONES
    AUTOMATIONS_INDEX("Ver automatizaciones"),
    AUTOMATIONS_CREATE("Crear automatizaciones"),
    AUTOMATIONS_EDIT("Editar automatizaciones"),
    AUTOMATIONS_VIEW("Ver detalles de automatizaciones"),
    AUTOMATIONS_EXECUTE("Ejecutar automatizaciones"),
    AUTOMATIONS_DELETE("Eliminar automatizaciones"),
    AUTOMATIONS_HISTORY("Ver histórico de automatizaciones"),
    AUTOMATIONS_DOWNLOAD("Descargar automatizaciones"),
    AUTOMATIONS_DOWNLOAD_ALL("Descargar todas las automatizaciones"),
    AUTOMATIONS_REPORT("Ejecutar automatizaciones en remoto"),
    AUTOMATIONS_SEARCH_BY_ID("Buscar automatizaciones por ID"),
    AUTOMATIONS_EXECUTESTEPS("Ver pasos de ejecución de automatizaciones"),

    // REFINAMIENTO HU / INVEST
    USER_STORY_INVEST_VALIDATE("Validar criterios INVEST en historias de usuario"),
    REFINEMENT_HU_INDEX("Ver refinamiento de historias de usuario"),
    
    // FILTROS SECTOR ECONOMÍA
    ECONOMIC_SECTOR_FILTERS_INDEX("Ver filtros sector economía"),
    ECONOMIC_SECTOR_FILTERS_CREATE("Crear filtros sector economía"),
    ECONOMIC_SECTOR_FILTERS_EDIT("Editar filtros sector economía"),
    ECONOMIC_SECTOR_FILTERS_DELETE("Eliminar filtros sector economía"),
    
    // FILTROS TIPOS PRUEBA
    TEST_TYPE_FILTERS_INDEX("Ver filtros tipos prueba"),
    TEST_TYPE_FILTERS_CREATE("Crear filtros tipos prueba"),
    TEST_TYPE_FILTERS_EDIT("Editar filtros tipos prueba"),
    TEST_TYPE_FILTERS_DELETE("Eliminar filtros tipos prueba"),
    
    // FILTROS TEST ESTÁNDAR
    STANDARD_TEST_FILTERS_INDEX("Ver filtros test estándar"),
    STANDARD_TEST_FILTERS_CREATE("Crear filtros test estándar"),
    STANDARD_TEST_FILTERS_EDIT("Editar filtros test estándar"),
    STANDARD_TEST_FILTERS_DELETE("Eliminar filtros test estándar"),
    
    // FILTROS SERVICIOS
    SERVICE_FILTERS_INDEX("Ver filtros servicios"),
    SERVICE_FILTERS_CREATE("Crear filtros servicios"),
    SERVICE_FILTERS_EDIT("Editar filtros servicios"),
    SERVICE_FILTERS_DELETE("Eliminar filtros servicios"),
    
    // BASE DE CONOCIMIENTO
    KNOWLEDGE_BASE_INDEX("Ver base de conocimiento"),
    KNOWLEDGE_BASE_VIEW("Ver detalles base de conocimiento"),
    KNOWLEDGE_BASE_SYNC("Sincronizar base de conocimiento con embeddings"),
    KNOWLEDGE_BASE_SYNC_UPDATE("Actualizar sincronización de base de conocimiento con embeddings"),
    KNOWLEDGE_BASE_SYNC_DELETE("Eliminar sincronización de base de conocimiento con embeddings"),
    KNOWLEDGE_RULES_CREATE("Crear reglas de conocimiento"),
    KNOWLEDGE_RULES_READ("Leer reglas de conocimiento"),
    KNOWLEDGE_RULES_EDIT("Editar reglas de conocimiento"),
    KNOWLEDGE_RULES_DELETE("Eliminar reglas de conocimiento"),
    KNOWLEDGE_BASE_ADMIN_READ("Ver administración base de conocimiento"),

    // ANÁLISIS DE RIESGO
    RISK_ANALYSIS_EXECUTE("Ejecutar análisis de riesgo"),
    RISK_ANALYSIS_READ("Ver análisis de riesgo"),
    RISK_ANALYSIS_VALIDATE("Validar análisis de riesgo"),
    RISK_ITEMS_EDIT("Editar ítems de riesgo"),
    SUGGESTED_CASES_VALIDATE("Validar casos sugeridos de riesgo"),
    
    // DASHBOARDS - ACTUALIZADOS SEGÚN MATRIZ
    DASHBOARD_LEADER_INDEX("Ver dashboard líder"),
    DASHBOARD_ANALYST_INDEX("Ver dashboard analista"),
    
    // PERFIL - MI PERFIL - NUEVOS PERMISOS
    PROFILE_VIEW("Ver mi perfil"),
    PROFILE_UPDATE("Actualizar mi perfil"),
    
    // PERFIL - CAMBIAR CONTRASEÑA - NUEVO PERMISO
    PROFILE_CHANGE_PASSWORD("Cambiar contraseña"),
    
    // PERFIL - ORGANIZACIÓN - NUEVOS PERMISOS
    PROFILE_ORGANIZATION_VIEW("Ver organización en perfil"),
    PROFILE_ORGANIZATION_UPDATE("Actualizar organización en perfil"),

    CONFIGURATION_INDEX("Ver configuración"),
    FILTER_INDEX("Ver filtros"),
    REPORTS_INDEX("Ver reportes"),
    SECURITY_INDEX("Ver seguridad"),
    LANGUAGE_INDEX("Ver idiomas"),
    LIBRARY_INDEX("Ver biblioteca"),
    EXTERNAL_INTEGRATIONS_INDEX("Ver integraciones externas"),
    
    // EXPORT EXTERNAL INTEGRATIONS
    EXPORT_EXTERNAL_INTEGRATIONS_INDEX("Ver exportaciones a integraciones externas"),
    LOG_EXPORT_EXTERNAL_INTEGRATIONS("Ver logs de exportación a integraciones externas"),
    LOG_EXPORT_EXTERNAL_INTEGRATIONS_AUDIT("Auditoría de exportaciones a integraciones externas"),
    LOG_EXPORT_EXTERNAL_INTEGRATIONS_HISTORY("Ver histórico de exportaciones a integraciones externas"),
    LOG_EXPORT_EXTERNAL_INTEGRATIONS_RETRY("Reintentar exportaciones a integraciones externas"),
    
    // LIBRARY APPLICATION
    LIBRARY_APPLICATION_INDEX("Ver aplicaciones de biblioteca"),
    LIBRARY_APPLICATION_VIEW("Ver detalles de aplicación de biblioteca"),
    LIBRARY_APPLICATION_CREATE("Crear aplicación de biblioteca"),
    LIBRARY_APPLICATION_EDIT("Editar aplicación de biblioteca"),
    LIBRARY_APPLICATION_DELETE("Eliminar aplicación de biblioteca"),
    
    // LIBRARY VIEW
    LIBRARY_VIEW_INDEX("Ver vistas de biblioteca"),
    LIBRARY_VIEW_VIEW("Ver detalles de vista de biblioteca"),
    LIBRARY_VIEW_CREATE("Crear vista de biblioteca"),
    LIBRARY_VIEW_EDIT("Editar vista de biblioteca"),
    LIBRARY_VIEW_DELETE("Eliminar vista de biblioteca"),
    
    // NOTIFICATIONS
    NOTIFICATION_INDEX("Ver notificaciones"),
    NOTIFICATION_VIEW("Ver detalles de notificación"),
    NOTIFICATION_CREATE("Crear notificación"),
    NOTIFICATION_EDIT("Editar notificación"),
    NOTIFICATION_DELETE("Eliminar notificación"),
    NOTIFICATION_MARK_READ("Marcar notificación como leída"),
    NOTIFICATION_MARK_UNREAD("Marcar notificación como no leída"),
    NOTIFICATION_MARK_ALL_READ("Marcar todas las notificaciones como leídas"),
    
    // ORGANIZATIONS (permisos adicionales)
    ORGANIZATIONS_VIEW("Ver detalles de organización"),
    ORGANIZATIONS_CREATE("Crear organización"),
    ORGANIZATIONS_EDIT("Editar organización"),
    ORGANIZATIONS_DELETE("Eliminar organización"),
    ORGANIZATIONS_EDIT_SLUG("Editar slug de organización"),
    ORGANIZATIONS_ACTIVE_INACTIVE("Activar/desactivar organización"),

    // ORGANIZATION AUDIT LOG
    ORGANIZATION_LOG("Ver log de auditoría de organización"),

    //REFINAMIENTO HU
    LOG_EXPORT_REFINEMENT_HU("Exportar Logs de Refinamiento HU"),
    LOG_EXPORT_REFINEMENT_HU_INDEX("Ver exportaciones de refinamiento HU"),
    LOG_EXPORT_REFINEMENT_HU_HISTORY("Ver histórico de exportaciones de refinamiento HU"),
    
    // TEST CASE VECTOR SYNC
    TEST_CASE_VECTOR_SYNC_INDEX("Ver sincronización de vectores de casos de prueba"),
    TEST_CASE_VECTOR_SYNC_VIEW("Ver detalles de sincronización de vectores"),
    TEST_CASE_VECTOR_SYNC_EXECUTE("Ejecutar sincronización de vectores"),
    TEST_CASE_VECTOR_SYNC_DELETE("Eliminar sincronización de vectores"),
    TEST_CASE_VECTOR_SYNC_DELETE_DISAPPROVED("Eliminar sincronizaciones desaprobadas"),
    TEST_CASE_VECTOR_SYNC_DESAPROVE("Desaprobar sincronización de vectores"),
    TEST_CASE_VECTOR_SYNC_EDIT("Editar sincronización de vectores"),
    TEST_CASE_VECTOR_SYNC_APROVE("Aprobar sincronización de vectores"),

    // PERFORMANCE SCRIPTS (Motor de Performance)
    PERFORMANCE_SCRIPTS_INDEX("Ver scripts de performance"),
    PERFORMANCE_SCRIPTS_CREATE("Crear scripts de performance"),
    PERFORMANCE_SCRIPTS_EDIT("Editar scripts de performance"),
    PERFORMANCE_SCRIPTS_VIEW("Ver detalles de scripts de performance"),
    PERFORMANCE_SCRIPTS_DELETE("Eliminar scripts de performance"),
    PERFORMANCE_SCRIPTS_EXPORT("Exportar scripts de performance a JMX"),
    PERFORMANCE_SCRIPTS_DUPLICATE("Duplicar scripts de performance"),
    PERFORMANCE_SCRIPTS_EXECUTE("Ejecutar scripts de performance"),

    // REPORTING DASHBOARD
    REPORTING_DASHBOARD_INDEX("Ver módulo de reporting dashboard"),
    REPORTING_DASHBOARD_CONSOLIDATED("Ver apartado consolidado del dashboard"),
    REPORTING_DASHBOARD_FUNCTIONAL("Ver apartado funcional del dashboard"),
    REPORTING_DASHBOARD_AUTOMATION("Ver apartado de automatización del dashboard"),
    REPORTING_DASHBOARD_PERFORMANCE("Ver apartado de performance del dashboard"),
    REPORTING_DASHBOARD_SECURITY("Ver apartado de seguridad del dashboard"),
    REPORTING_DASHBOARD_EXPORT_PDF("Exportar dashboard a PDF"),
    REPORTING_DASHBOARD_EXPORT_CSV("Exportar dashboard a CSV"),

    // ASISTENTE IA KRAKEN — FEAT-14
    KRAKEN_ASSISTANT_USE("Usar el Asistente IA Kraken");
    private final String description;

    Permission(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }

    /**
     * Obtiene el módulo al que pertenece el permiso basado en el prefijo
     */
    public String getModule() {
        String name = this.name();
        if (name.startsWith("TEST_CASES_RECOMMENDED_")) return "TEST_CASES_RECOMMENDED";
        if (name.startsWith("TEST_CASE_GENERATOR_")) return "TEST_CASE_GENERATOR";
        if (name.startsWith("TEST_CASE_DESIGN_")) return "TEST_CASE_DESIGN";
        if (name.startsWith("STRATEGY_")) return "STRATEGY";
        if (name.startsWith("QUALITY_REPORTS_")) return "QUALITY_REPORTS";
        if (name.startsWith("EFFECTIVENESS_REPORTS_")) return "EFFECTIVENESS_REPORTS";
        if (name.startsWith("PROMPTS_")) return "PROMPTS";
        if (name.equals("PROMPTS_MASTER")) return "PROMPTS";
        if (name.startsWith("ROLES_")) return "ROLES_PERMISSIONS";
        if (name.startsWith("AI_PROVIDERS_")) return "AI_PROVIDERS";
        if (name.startsWith("USERS_")) return "USERS";
        if (name.startsWith("USER_")) return "USERS";
        if (name.equals("USER_READ")) return "USERS";
        if (name.equals("USER_WRITE")) return "USERS";
        if (name.startsWith("ORGANIZATIONS_")) return "ORGANIZATIONS";
        if (name.equals("ORGANIZATION_LOG")) return "ORGANIZATIONS";
        if (name.equals("MANAGEMENT_ORGANIZATIONS")) return "ORGANIZATIONS";
        if (name.startsWith("LOGS_")) return "LOGS";
        if (name.startsWith("OBJECT_LIBRARY_")) return "OBJECT_LIBRARY";
        if (name.startsWith("AUTOMATIONS_")) return "AUTOMATIONS";
        if (name.startsWith("ECONOMIC_SECTOR_FILTERS_")) return "ECONOMIC_SECTOR_FILTERS";
        if (name.startsWith("TEST_TYPE_FILTERS_")) return "TEST_TYPE_FILTERS";
        if (name.startsWith("STANDARD_TEST_FILTERS_")) return "STANDARD_TEST_FILTERS";
        if (name.startsWith("SERVICE_FILTERS_")) return "SERVICE_FILTERS";
        if (name.startsWith("KNOWLEDGE_BASE_")) return "KNOWLEDGE_BASE";
        if (name.startsWith("RISK_ANALYSIS_")) return "RISK_ANALYSIS";
        if (name.startsWith("RISK_ITEMS_")) return "RISK_ANALYSIS";
        if (name.startsWith("SUGGESTED_CASES_")) return "RISK_ANALYSIS";
        if (name.startsWith("PERFORMANCE_SCRIPTS_")) return "PERFORMANCE_SCRIPTS";
        if (name.startsWith("REPORTING_DASHBOARD_")) return "REPORTING_DASHBOARD";
        if (name.startsWith("DASHBOARD_")) return "DASHBOARD";
        if (name.startsWith("PROFILE_")) return "PROFILE";
        if (name.startsWith("CONFIGURATION_")) return "CONFIGURATION";
        if (name.startsWith("FILTER_")) return "FILTER";
        if (name.startsWith("REPORTS_")) return "REPORTS";
        if (name.startsWith("SECURITY_")) return "SECURITY";
        if (name.startsWith("LANGUAGE_")) return "LANGUAGE";
        if (name.startsWith("LIBRARY_APPLICATION_")) return "LIBRARY_APPLICATION";
        if (name.startsWith("LIBRARY_VIEW_")) return "LIBRARY_VIEW";
        if (name.startsWith("LIBRARY_")) return "LIBRARY";
        if (name.startsWith("EXTERNAL_INTEGRATIONS_")) return "EXTERNAL_INTEGRATIONS";
        if (name.startsWith("LOG_EXPORT_EXTERNAL_INTEGRATIONS")) return "EXPORT_EXTERNAL_INTEGRATIONS";
        if (name.startsWith("EXPORT_EXTERNAL_INTEGRATIONS_")) return "EXPORT_EXTERNAL_INTEGRATIONS";
        if (name.startsWith("NOTIFICATION_")) return "NOTIFICATION";
        if (name.startsWith("TEST_CASE_VECTOR_SYNC_")) return "TEST_CASE_VECTOR_SYNC";
        if (name.startsWith("AUDIT_")) return "AUDIT";
        if (name.startsWith("REFINEMENT_HU_")) return "REFINEMENT_HU";
        if(name.startsWith("LOG_EXPORT_")) return "LOG_EXPORT";
        if(name.startsWith("LOG_EXPORT_REFINEMENT_HU_")) return "LOG_EXPORT_REFINEMENT_HU";
        return "GENERAL";
    }

    /**
     * Verifica si es un permiso de solo lectura
     */
    public boolean isReadOnly() {
        String name = this.name();
        return name.contains("_INDEX") || name.contains("_VIEW") || 
               name.equals("DASHBOARD_LEADER_INDEX") || name.equals("DASHBOARD_ANALYST_INDEX") ||
               name.equals("PROFILE_VIEW") || name.equals("PROFILE_ORGANIZATION_VIEW");
    }

    /**
     * Verifica si es un permiso de escritura/modificación
     */
    public boolean isWritePermission() {
        String name = this.name();
        return name.contains("_CREATE") || name.contains("_EDIT") || name.contains("_DELETE") || 
               name.contains("_APPROVE") || name.contains("_EXECUTE") || name.contains("_PROCESS") ||
               name.contains("_UPDATE") || name.equals("PROFILE_CHANGE_PASSWORD");
    }

    /**
     * Verifica si es un permiso relacionado con el perfil personal
     */
    public boolean isProfilePermission() {
        return this.name().startsWith("PROFILE_");
    }

    /**
     * Verifica si es un permiso de dashboard
     */
    public boolean isDashboardPermission() {
        return this.name().startsWith("DASHBOARD_");
    }
}