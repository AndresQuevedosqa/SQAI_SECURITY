package com.kraken.services.v1.reporting;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.kraken.dto.requests.v1.reporting.ReportingDashboardFilterRequestDTO;
import com.kraken.enums.Permission;
import com.kraken.models.LibraryApplication;
import com.kraken.models.Organization;
import com.kraken.models.Role;
import com.kraken.models.User;
import com.kraken.repositories.LibraryApplicationRepository;
import com.kraken.repositories.OrganizationRepository;
import com.kraken.utilities.SecurityUtils;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReportingDashboardAccessService {

    private final SecurityUtils securityUtils;
    private final OrganizationRepository organizationRepository;
    private final LibraryApplicationRepository libraryApplicationRepository;

    public ReportingAccessContext resolve(ReportingDashboardFilterRequestDTO filters) {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String defaultOrganizationId = requireDefaultOrganization(currentUser);
        boolean admin = isAdmin(currentUser);

        String requestedOrganizationId = normalize(filters.getOrganizationId());
        String organizationId = requestedOrganizationId == null ? defaultOrganizationId : requestedOrganizationId;

        if (!admin && !organizationId.equals(defaultOrganizationId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acceso denegado");
        }

        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Acceso denegado"));

        if (!admin && (organization.getActive() == null || organization.getActive() == 0)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acceso denegado");
        }

        List<String> projectIds = resolveProjectIds(organizationId, normalize(filters.getProjectId()));
        LocalDateTime from = resolveFrom(filters.getDateFrom());
        LocalDateTime to = resolveTo(filters.getDateTo());
        String projectName = resolveProjectName(normalize(filters.getProjectId()), projectIds);
        Set<String> grantedPermissions = resolvePermissionCodes(currentUser);

        return new ReportingAccessContext(
                currentUser,
                organizationId,
                organization.getName(),
                admin,
            grantedPermissions,
                projectIds,
                projectName,
                from,
                to,
                normalize(filters.getTestType()),
                normalize(filters.getScriptType()));
    }

    private List<String> resolveProjectIds(String organizationId, String projectId) {
        if (projectId == null) {
            return libraryApplicationRepository.findLibraryApplicationIdsByOrganizationId(organizationId);
        }

        LibraryApplication application = libraryApplicationRepository.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Acceso denegado"));

        if (!organizationId.equals(application.getOrganizationId()) || application.getDeletedAt() != null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acceso denegado");
        }

        return List.of(projectId);
    }

    private String resolveProjectName(String projectId, List<String> projectIds) {
        String resolvedProjectId = projectId;
        if (resolvedProjectId == null && projectIds.size() == 1) {
            resolvedProjectId = projectIds.get(0);
        }
        if (resolvedProjectId == null) {
            return null;
        }

        LibraryApplication app = libraryApplicationRepository.findById(resolvedProjectId).orElse(null);
        return app != null ? app.getName() : null;
    }

    private String requireDefaultOrganization(User user) {
        if (user.getDefaultOrganization() == null || normalize(user.getDefaultOrganization().getId()) == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acceso denegado");
        }
        return user.getDefaultOrganization().getId();
    }

    private boolean isAdmin(User user) {
        return user.getRoles().stream()
                .map(Role::getName)
                .filter(roleName -> roleName != null)
                .map(roleName -> roleName.toUpperCase(Locale.ROOT))
                .anyMatch(roleName -> roleName.contains("ADMIN") || roleName.contains("SUPER"));
    }

    private Set<String> resolvePermissionCodes(User user) {
        return user.getRoles().stream()
                .filter(role -> role.getPermissions() != null)
                .flatMap(role -> role.getPermissions().stream())
                .map(com.kraken.models.Permission::getCode)
                .filter(code -> code != null && !code.isBlank())
                .map(String::trim)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private LocalDateTime resolveFrom(LocalDate dateFrom) {
        if (dateFrom != null) {
            return dateFrom.atStartOfDay();
        }
        return YearMonth.now().atDay(1).atStartOfDay();
    }

    private LocalDateTime resolveTo(LocalDate dateTo) {
        if (dateTo != null) {
            return dateTo.atTime(LocalTime.MAX);
        }
        return YearMonth.now().atEndOfMonth().atTime(LocalTime.MAX);
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    public boolean hasPermission(ReportingAccessContext context, Permission permission) {
        if (context == null || permission == null) {
            return false;
        }
        if (context.admin()) {
            return true;
        }
        return context.grantedPermissions().contains(permission.name());
    }

    public boolean canAccessSection(ReportingAccessContext context, String section) {
        if (context == null || section == null || section.isBlank()) {
            return false;
        }
        String normalized = section.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "consolidated" -> hasPermission(context, Permission.REPORTING_DASHBOARD_CONSOLIDATED);
            case "functional" -> hasPermission(context, Permission.REPORTING_DASHBOARD_FUNCTIONAL);
            case "automation" -> hasPermission(context, Permission.REPORTING_DASHBOARD_AUTOMATION);
            case "performance" -> hasPermission(context, Permission.REPORTING_DASHBOARD_PERFORMANCE);
            case "security" -> hasPermission(context, Permission.REPORTING_DASHBOARD_SECURITY);
            default -> false;
        };
    }

    public boolean canExportCsv(ReportingAccessContext context) {
        return hasPermission(context, Permission.REPORTING_DASHBOARD_EXPORT_CSV);
    }

    public boolean canExportPdf(ReportingAccessContext context) {
        return hasPermission(context, Permission.REPORTING_DASHBOARD_EXPORT_PDF);
    }

    public record ReportingAccessContext(
            User user,
            String organizationId,
            String organizationName,
            boolean admin,
            Set<String> grantedPermissions,
            List<String> projectIds,
            String projectName,
            LocalDateTime dateFrom,
            LocalDateTime dateTo,
            String testType,
            String scriptType) {
    }
}