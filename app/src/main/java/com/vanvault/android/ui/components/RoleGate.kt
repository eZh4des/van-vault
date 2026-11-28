package com.vanvault.android.ui.components

import androidx.compose.runtime.Composable
import com.vanvault.android.domain.model.UserRole

/**
 * Compuerta declarativa de acceso basado en roles (RBAC).
 *
 * Renderiza [content] únicamente cuando [currentRole] está contenido en [allowedRoles].
 * Permite ocultar controles privilegiados (FAB de gestión de inventario, acciones
 * administrativas, etc.) de forma consistente sin duplicar lógica condicional.
 */
@Composable
fun RoleGate(
    allowedRoles: Set<UserRole>,
    currentRole: UserRole,
    content: @Composable () -> Unit
) {
    if (currentRole in allowedRoles) {
        content()
    }
}

/**
 * Compuerta declarativa exclusiva para el Super Administrador de la plataforma.
 *
 * Renderiza [content] únicamente cuando [isSuperAdmin] es `true`.
 */
@Composable
fun SuperAdminGate(
    isSuperAdmin: Boolean,
    content: @Composable () -> Unit
) {
    if (isSuperAdmin) {
        content()
    }
}
