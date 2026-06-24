package com.kraken.enums;

import java.util.Set;

public enum SystemRole {
    ADMINISTRATOR("Administrador del Sistema", Set.of(
        // CASOS DE PRUEBA RECOMENDADOS - Solo auditoría
        Permission.TEST_CASES_RECOMMENDED_AUDIT,

        // DISEÑO DE CASOS DE PRUEBA / ESTRATEGIAS - Acceso completo
        Permission.TEST_CASE_DESIGN_INDEX,
        Permission.STRATEGY_GENERATE,
        Permission.STRATEGY_READ,
        Permission.STRATEGY_EDIT,
        Permission.STRATEGY_APPROVE,
        Permission.STRATEGY_COMMENT,
        Permission.STRATEGY_EXPORT,
        
        // GENERADOR CASOS DE PRUEBA - Solo auditoría
        Permission.TEST_CASE_GENERATOR_AUDIT,
        
        // REPORTES CALIDAD - Acceso completo
        Permission.QUALITY_REPORTS_GENERATE,
        Permission.QUALITY_REPORTS_INDEX,
        
        // REPORTES EFECTIVIDAD - Acceso completo
        Permission.EFFECTIVENESS_REPORTS_GENERATE,
        Permission.EFFECTIVENESS_REPORTS_INDEX,
        
        // PROMPTS - Sin permisos específicos
        
        // ROLES Y PERMISOS - Acceso completo
        Permission.ROLES_INDEX,
        Permission.ROLES_CREATE,
        Permission.ROLES_EDIT,
        Permission.ROLES_DELETE,
        Permission.ROLES_INDEX_PERMISSIONS,
        
        // AI-PROVIDERS - Acceso completo
        Permission.AI_PROVIDERS_INDEX,
        Permission.AI_PROVIDERS_VIEW,
        Permission.AI_PROVIDERS_EDIT,
        Permission.AI_PROVIDERS_CREATE,
        
        // USUARIOS - Acceso completo
        Permission.USERS_INDEX,
        Permission.USERS_CREATE,
        Permission.USERS_EDIT,
        Permission.USERS_DELETE,
        
        // ORGANIZACIONES - Acceso completo
        Permission.ORGANIZATIONS_INDEX,
        
        // LOGS - Acceso completo
        Permission.LOGS_INDEX,
        
        // BIBLIOTECA OBJETOS - Sin permisos
        
        // AUTOMATIZACIONES - Acceso completo
        Permission.AUTOMATIONS_INDEX,
        Permission.AUTOMATIONS_CREATE,
        Permission.AUTOMATIONS_EDIT,
        Permission.AUTOMATIONS_VIEW,
        Permission.AUTOMATIONS_EXECUTE,
        Permission.AUTOMATIONS_DELETE,
        Permission.AUTOMATIONS_HISTORY,
        Permission.AUTOMATIONS_DOWNLOAD,
        Permission.AUTOMATIONS_DOWNLOAD_ALL,
        
        // FILTROS SECTOR ECONOMÍA - Acceso completo
        Permission.ECONOMIC_SECTOR_FILTERS_INDEX,
        Permission.ECONOMIC_SECTOR_FILTERS_CREATE,
        Permission.ECONOMIC_SECTOR_FILTERS_EDIT,
        Permission.ECONOMIC_SECTOR_FILTERS_DELETE,
        
        // FILTROS TIPOS PRUEBA - Acceso completo
        Permission.TEST_TYPE_FILTERS_INDEX,
        Permission.TEST_TYPE_FILTERS_CREATE,
        Permission.TEST_TYPE_FILTERS_EDIT,
        Permission.TEST_TYPE_FILTERS_DELETE,
        
        // FILTROS TEST ESTÁNDAR - Acceso completo
        Permission.STANDARD_TEST_FILTERS_INDEX,
        Permission.STANDARD_TEST_FILTERS_CREATE,
        Permission.STANDARD_TEST_FILTERS_EDIT,
        Permission.STANDARD_TEST_FILTERS_DELETE,
        
        // FILTROS SERVICIOS - Acceso completo
        Permission.SERVICE_FILTERS_INDEX,
        Permission.SERVICE_FILTERS_CREATE,
        Permission.SERVICE_FILTERS_EDIT,
        Permission.SERVICE_FILTERS_DELETE,
        
        // BASE DE CONOCIMIENTO - Acceso completo
        Permission.KNOWLEDGE_BASE_INDEX,
        Permission.KNOWLEDGE_BASE_VIEW,
        Permission.KNOWLEDGE_BASE_SYNC,
        Permission.KNOWLEDGE_BASE_SYNC_UPDATE,
        Permission.KNOWLEDGE_BASE_SYNC_DELETE,
        
        // PERFORMANCE SCRIPTS - Acceso completo
        Permission.PERFORMANCE_SCRIPTS_INDEX,
        Permission.PERFORMANCE_SCRIPTS_CREATE,
        Permission.PERFORMANCE_SCRIPTS_EDIT,
        Permission.PERFORMANCE_SCRIPTS_VIEW,
        Permission.PERFORMANCE_SCRIPTS_DELETE,
        Permission.PERFORMANCE_SCRIPTS_EXPORT,
        Permission.PERFORMANCE_SCRIPTS_DUPLICATE,
        Permission.PERFORMANCE_SCRIPTS_EXECUTE,
        
        // DASHBOARDS - Acceso completo
        Permission.DASHBOARD_LEADER_INDEX,
        Permission.DASHBOARD_ANALYST_INDEX,
        
        // PERFIL - Acceso completo
        Permission.PROFILE_VIEW,
        Permission.PROFILE_UPDATE,
        Permission.PROFILE_CHANGE_PASSWORD,
        Permission.PROFILE_ORGANIZATION_VIEW,
        Permission.PROFILE_ORGANIZATION_UPDATE,
        Permission.CONFIGURATION_INDEX,
        Permission.FILTER_INDEX,
        Permission.REPORTS_INDEX,
        Permission.SECURITY_INDEX,
        Permission.LANGUAGE_INDEX,
        Permission.LIBRARY_INDEX,
        Permission.EXTERNAL_INTEGRATIONS_INDEX
    )),
    
    TEST_LEADER("Líder de Pruebas", Set.of(
        // CASOS DE PRUEBA RECOMENDADOS - Gestión completa
        Permission.TEST_CASES_RECOMMENDED_INDEX,
        Permission.TEST_CASES_RECOMMENDED_EDIT,
        Permission.TEST_CASES_RECOMMENDED_DELETE,
        Permission.TEST_CASES_RECOMMENDED_SYNC,
        Permission.TEST_CASES_RECOMMENDED_APPROVE,
        Permission.TEST_CASES_RECOMMENDED_FILTER,

        // DISEÑO DE CASOS DE PRUEBA / ESTRATEGIAS - Acceso completo
        Permission.TEST_CASE_DESIGN_INDEX,
        Permission.STRATEGY_GENERATE,
        Permission.STRATEGY_READ,
        Permission.STRATEGY_EDIT,
        Permission.STRATEGY_APPROVE,
        Permission.STRATEGY_COMMENT,
        Permission.STRATEGY_EXPORT,
        
        // GENERADOR CASOS DE PRUEBA - Solo auditoría
        Permission.TEST_CASE_GENERATOR_AUDIT,
        
        // REPORTES CALIDAD - Acceso completo
        Permission.QUALITY_REPORTS_GENERATE,
        Permission.QUALITY_REPORTS_INDEX,
        
        // REPORTES EFECTIVIDAD - Acceso completo
        Permission.EFFECTIVENESS_REPORTS_GENERATE,
        Permission.EFFECTIVENESS_REPORTS_INDEX,
        
        // PROMPTS - Gestión completa
        Permission.PROMPTS_INDEX,
        Permission.PROMPTS_CREATE,
        Permission.PROMPTS_EDIT,
        Permission.PROMPTS_DELETE,
        Permission.PROMPTS_SHARE,
        Permission.PROMPTS_APPROVE,
        Permission.PROMPTS_DISAPPROVE,
        
        // ROLES Y PERMISOS - Sin permisos
        
        // AI-PROVIDERS - Sin permisos
        
        // USUARIOS - Sin permisos
        
        // ORGANIZACIONES - Sin permisos
        
        // LOGS - Sin permisos
        
        // BIBLIOTECA OBJETOS - Sin permisos
        
        // AUTOMATIZACIONES - Acceso completo
        Permission.AUTOMATIONS_INDEX,
        Permission.AUTOMATIONS_CREATE,
        Permission.AUTOMATIONS_EDIT,
        Permission.AUTOMATIONS_VIEW,
        Permission.AUTOMATIONS_EXECUTE,
        Permission.AUTOMATIONS_HISTORY,
        Permission.AUTOMATIONS_DOWNLOAD,
        Permission.AUTOMATIONS_DOWNLOAD_ALL,
        
        // FILTROS SECTOR ECONOMÍA - Sin permisos
        
        // FILTROS TIPOS PRUEBA - Sin permisos
        
        // FILTROS TEST ESTÁNDAR - Sin permisos
        
        // FILTROS SERVICIOS - Sin permisos
        
        // BASE DE CONOCIMIENTO - Acceso de lectura
        Permission.KNOWLEDGE_BASE_INDEX,
        Permission.KNOWLEDGE_BASE_VIEW,
        Permission.KNOWLEDGE_BASE_SYNC,
        
        // PERFORMANCE SCRIPTS - Acceso completo incluyendo delete
        Permission.PERFORMANCE_SCRIPTS_INDEX,
        Permission.PERFORMANCE_SCRIPTS_CREATE,
        Permission.PERFORMANCE_SCRIPTS_EDIT,
        Permission.PERFORMANCE_SCRIPTS_VIEW,
        Permission.PERFORMANCE_SCRIPTS_DELETE,
        Permission.PERFORMANCE_SCRIPTS_EXPORT,
        Permission.PERFORMANCE_SCRIPTS_DUPLICATE,
        Permission.PERFORMANCE_SCRIPTS_EXECUTE,
        
        // DASHBOARDS - Acceso completo
        Permission.DASHBOARD_LEADER_INDEX,
        Permission.DASHBOARD_ANALYST_INDEX,
        
        // PERFIL - Acceso completo
        Permission.PROFILE_VIEW,
        Permission.PROFILE_UPDATE,
        Permission.PROFILE_CHANGE_PASSWORD,
        Permission.PROFILE_ORGANIZATION_VIEW,
        Permission.PROFILE_ORGANIZATION_UPDATE
    )),
    
    TEST_ANALYST("Analista de Pruebas", Set.of(
        // CASOS DE PRUEBA RECOMENDADOS - Solo ver y filtrar
        Permission.TEST_CASES_RECOMMENDED_INDEX,
        Permission.TEST_CASES_RECOMMENDED_FILTER,

        // DISEÑO DE CASOS DE PRUEBA / ESTRATEGIAS - Sin aprobación
        Permission.TEST_CASE_DESIGN_INDEX,
        Permission.STRATEGY_GENERATE,
        Permission.STRATEGY_READ,
        Permission.STRATEGY_EDIT,
        Permission.STRATEGY_COMMENT,
        Permission.STRATEGY_EXPORT,
        
        // GENERADOR CASOS DE PRUEBA - Operaciones de análisis
        Permission.TEST_CASE_GENERATOR_SUGGEST_PROMPT,
        Permission.TEST_CASE_GENERATOR_PROCESS,
        Permission.TEST_CASE_GENERATOR_RECOMMEND,
        Permission.TEST_CASE_GENERATOR_ACCEPT,
        Permission.TEST_CASE_GENERATOR_EDIT,
        Permission.TEST_CASE_GENERATOR_COPY,
        Permission.TEST_CASE_GENERATOR_FINALIZE,
        Permission.TEST_CASE_GENERATOR_DELETE,
        
        // REPORTES CALIDAD - Sin permisos
        
        // REPORTES EFECTIVIDAD - Sin permisos
        
        // PROMPTS - Sin permisos
        
        // ROLES Y PERMISOS - Sin permisos
        
        // AI-PROVIDERS - Sin permisos
        
        // USUARIOS - Sin permisos
        
        // ORGANIZACIONES - Sin permisos
        
        // LOGS - Sin permisos
        
        // BIBLIOTECA OBJETOS - Sin permisos
        
        // AUTOMATIZACIONES - Sin permisos
        
        // FILTROS SECTOR ECONOMÍA - Sin permisos
        
        // FILTROS TIPOS PRUEBA - Sin permisos
        
        // FILTROS TEST ESTÁNDAR - Sin permisos
        
        // FILTROS SERVICIOS - Sin permisos
        
        // BASE DE CONOCIMIENTO - Acceso para sincronización operativa
        Permission.KNOWLEDGE_BASE_INDEX,
        Permission.KNOWLEDGE_BASE_VIEW,
        Permission.KNOWLEDGE_BASE_SYNC,
        
        // PERFORMANCE SCRIPTS - Acceso sin delete (no pueden eliminar)
        Permission.PERFORMANCE_SCRIPTS_INDEX,
        Permission.PERFORMANCE_SCRIPTS_CREATE,
        Permission.PERFORMANCE_SCRIPTS_EDIT,
        Permission.PERFORMANCE_SCRIPTS_VIEW,
        Permission.PERFORMANCE_SCRIPTS_EXPORT,
        Permission.PERFORMANCE_SCRIPTS_DUPLICATE,
        Permission.PERFORMANCE_SCRIPTS_EXECUTE,

        // INTEGRACIONES EXTERNAS - Exportar casos a Jira/AzureDevOps
        Permission.EXTERNAL_INTEGRATIONS_INDEX,

        // DASHBOARDS - Acceso completo
        Permission.DASHBOARD_LEADER_INDEX,
        Permission.DASHBOARD_ANALYST_INDEX,

        // PERFIL - Acceso completo
        Permission.PROFILE_VIEW,
        Permission.PROFILE_UPDATE,
        Permission.PROFILE_CHANGE_PASSWORD,
        Permission.PROFILE_ORGANIZATION_VIEW,
        Permission.PROFILE_ORGANIZATION_UPDATE
    )),

    IA_ASSISTANT("Asistente de IA (Sistema)", Set.of(
        // Sin permisos específicos de la matriz - Solo operaciones automáticas del sistema
        // Este rol se mantiene para operaciones internas del sistema de IA
    ));

    private final String displayName;
    private final Set<Permission> permissions;

    SystemRole(String displayName, Set<Permission> permissions) {
        this.displayName = displayName;
        this.permissions = permissions;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Set<Permission> getPermissions() {
        return permissions;
    }

    public boolean hasPermission(Permission permission) {
        return permissions.contains(permission);
    }

    /**
     * Obtiene todos los permisos de un módulo específico para este rol
     */
    public Set<Permission> getModulePermissions(String module) {
        return permissions.stream()
            .filter(permission -> permission.getModule().equals(module))
            .collect(java.util.stream.Collectors.toSet());
    }

    /**
     * Verifica si el rol tiene algún permiso en un módulo específico
     */
    public boolean hasModuleAccess(String module) {
        return permissions.stream()
            .anyMatch(permission -> permission.getModule().equals(module));
    }

    /**
     * Cuenta la cantidad de permisos del rol
     */
    public int getPermissionCount() {
        return permissions.size();
    }
}