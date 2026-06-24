/**
 * GUÍA DE USO: @CheckOrganizationActive
 * 
 * Esta anotación valida automáticamente que la organización del usuario autenticado esté activa
 * antes de permitir acceso a un endpoint. Los usuarios con rol ADMIN o SUPER-ADMIN no se ven
 * afectados por esta validación.
 * 
 * INSTALACIÓN:
 * - La anotación ya está implementada y activa en el sistema
 * - El Aspect (OrganizationActiveAspect) ya está configurado
 * - El manejador de excepciones (GlobalExceptionHandler) ya está configurado
 * 
 * CÓMO USAR:
 * 
 * Paso 1: Importar la anotación
 * ----------------------------
 * import com.kraken.annotations.CheckOrganizationActive;
 * 
 * Paso 2: Agregar la anotación al método del controlador
 * -------------------------------------------------------
 * 
 * EJEMPLO 1: GET - Obtener usuario por ID
 * ========================================
 * @GetMapping("/{id}")
 * @CheckOrganizationActive  // Agregar esta línea
 * @RequirePermission(Permission.USERS_INDEX)
 * public ResponseEntity<UserResponseDTO> getUserById(@PathVariable String id) {
 *     UserResponseDTO user = userService.getUserById(id);
 *     return ResponseEntity.ok(user);
 * }
 * 
 * EJEMPLO 2: POST - Crear usuario
 * ================================
 * @PostMapping
 * @CheckOrganizationActive  // Agregar esta línea
 * @RequirePermission(Permission.USERS_CREATE)
 * public ResponseEntity<Object> createUser(@RequestBody UserRequestDTO userDTO) {
 *     UserResponseDTO createdUser = userService.createUser(userDTO);
 *     return ResponseEntity.status(HttpStatus.CREATED).body(createdUser);
 * }
 * 
 * EJEMPLO 3: PUT - Actualizar usuario
 * ====================================
 * @PutMapping("/{id}")
 * @CheckOrganizationActive  // Agregar esta línea
 * @RequirePermission(Permission.USERS_EDIT)
 * public ResponseEntity<Object> updateUser(
 *         @PathVariable String id, 
 *         @Valid @RequestBody UserRequestDTO userDTO) {
 *     UserResponseDTO updatedUser = userService.updateUser(id, userDTO);
 *     return ResponseEntity.ok(updatedUser);
 * }
 * 
 * EJEMPLO 4: DELETE - Eliminar usuario
 * =====================================
 * @DeleteMapping("/{userId}")
 * @CheckOrganizationActive  // Agregar esta línea
 * @RequirePermission(Permission.USERS_DELETE)
 * public ResponseEntity<Object> deleteUser(@PathVariable("userId") String id) {
 *     userService.deleteUser(id);
 *     return ResponseEntity.noContent().build();
 * }
 * 
 * 
 * ¿QUÉ SUCEDE CUANDO SE USA?
 * ==========================
 * 
 * 1. ANTES de ejecutar el método del controlador, el Aspect (OrganizationActiveAspect) intercepta la llamada
 * 
 * 2. Obtiene el usuario autenticado y su organización por defecto
 * 
 * 3. Si el usuario es ADMIN o SUPER-ADMIN:
 *    -> La validación se salta (permite acceso sin restricciones)
 * 
 * 4. Si el usuario NO es ADMIN/SUPER-ADMIN:
 *    -> Verifica si la organización está activa (campo 'active' = 1)
 *    -> Si está activa: permite acceso ✅
 *    -> Si está inactiva: lanza InactiveOrganizationException ❌
 * 
 * 5. Si se lanza la excepción, el GlobalExceptionHandler la captura y retorna:
 * 
 *    {
 *      "success": false,
 *      "message": "No tienes permisos para acceder a este módulo",
 *      "errors": [
 *        {
 *          "field": "organization",
 *          "message": "No tienes permisos para acceder a este módulo"
 *        }
 *      ],
 *      "status": 403
 *    }
 * 
 * 
 * RESPUESTA DE ERROR (HTTP 403 FORBIDDEN):
 * ==========================================
 * 
 * Cuando un usuario intenta acceder a un endpoint anotado con @CheckOrganizationActive
 * y su organización está inactiva:
 * 
 * HTTP Status: 403 FORBIDDEN
 * Content-Type: application/json
 * 
 * {
 *   "success": false,
 *   "message": "No tienes permisos para acceder a este módulo",
 *   "errors": [
 *     {
 *       "field": "organization",
 *       "message": "No tienes permisos para acceder a este módulo"
 *     }
 *   ],
 *   "status": 403
 * }
 * 
 * 
 * LOGS GENERADOS:
 * ===============
 * 
 * DEBUG: Usuario {username} es ADMIN o SUPER-ADMIN, validación de organización saltada
 * -> Cuando un usuario ADMIN/SUPER-ADMIN accede
 * 
 * WARN: Usuario {username} intentó acceder con organización inactiva: {organizationId}
 * -> Cuando un usuario intenta acceder con organización inactiva
 * 
 * DEBUG: Validación de organización activa pasada para usuario: {username}
 * -> Cuando la validación pasa exitosamente
 * 
 * 
 * NOTAS IMPORTANTES:
 * ==================
 * 
 * ✅ No afecta a usuarios ADMIN o SUPER-ADMIN
 * ✅ Funciona con todos los métodos HTTP (GET, POST, PUT, PATCH, DELETE)
 * ✅ Se ejecuta ANTES de que se ejecute el método del controlador
 * ✅ Compatible con @RequirePermission y otras anotaciones
 * ✅ Manejo automático de errores a través del GlobalExceptionHandler
 * ✅ No requiere cambios en la lógica de negocio
 * 
 * ❌ Solo valida si la organización está activa
 * ❌ No valida permisos (para eso está @RequirePermission)
 * ❌ Si el usuario no tiene organización por defecto, se deniega acceso
 * 
 * 
 * EJEMPLO COMPLETO EN UN CONTROLADOR:
 * ====================================
 * 
 * @RestController
 * @RequestMapping("/api/v1/users")
 * @RequiredArgsConstructor
 * public class UserController {
 *     
 *     private final UserServiceInterface userService;
 * 
 *     @GetMapping
 *     @CheckOrganizationActive
 *     @RequirePermission(Permission.USERS_INDEX)
 *     public ResponseEntity<List<UserResponseDTO>> getAllUsers() {
 *         List<UserResponseDTO> users = userService.getAllUsers();
 *         return ResponseEntity.ok(users);
 *     }
 *     
 *     @PostMapping
 *     @CheckOrganizationActive
 *     @RequirePermission(Permission.USERS_CREATE)
 *     public ResponseEntity<Object> createUser(@RequestBody UserRequestDTO userDTO) {
 *         UserResponseDTO createdUser = userService.createUser(userDTO);
 *         return ResponseEntity.status(HttpStatus.CREATED).body(createdUser);
 *     }
 *     
 *     @PutMapping("/{id}")
 *     @CheckOrganizationActive
 *     @RequirePermission(Permission.USERS_EDIT)
 *     public ResponseEntity<UserResponseDTO> updateUser(
 *             @PathVariable String id, 
 *             @RequestBody UserRequestDTO userDTO) {
 *         UserResponseDTO updatedUser = userService.updateUser(id, userDTO);
 *         return ResponseEntity.ok(updatedUser);
 *     }
 *     
 *     @DeleteMapping("/{id}")
 *     @CheckOrganizationActive
 *     @RequirePermission(Permission.USERS_DELETE)
 *     public ResponseEntity<Void> deleteUser(@PathVariable String id) {
 *         userService.deleteUser(id);
 *         return ResponseEntity.noContent().build();
 *     }
 * }
 * 
 * 
 * CAMBIOS SIN AFECTAR FUNCIONALIDAD ACTUAL:
 * ==========================================
 * 
 * La implementación ha sido diseñada para ser completamente transparente:
 * 
 * - Los endpoints EXISTENTES funcionan sin cambios
 * - Se agrega la anotación SOLO a los métodos que la necesitan
 * - Los usuarios ADMIN/SUPER-ADMIN no son afectados
 * - El manejo de errores es automático y consistente
 * - No se requieren cambios en la base de datos
 * - No se modifican servicios ni repositorios existentes
 */
