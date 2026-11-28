package com.vanvault.android.domain.model

/**
 * Rol de un usuario en la plataforma VanVault (modelo de 3 roles).
 *
 * **Reglas de negocio**:
 *  - [CLIENT]: usuario cliente que contrata y consulta servicios.
 *  - [TECHNICIAN]: técnico de campo que atiende servicios y gestiona inventario.
 *  - [ADMIN]: administrador con panel de analítica, gestión de usuarios e inventario.
 *  - Al registrarse desde la app ([com.vanvault.android.domain.usecase.RegisterUseCase]),
 *    todo usuario es [CLIENT] salvo [PLATFORM_ADMIN_EMAIL] que se inicializa como [ADMIN].
 *  - El rol oficial se persiste en RTDB `/users/{uid}/role` usando [key].
 */
enum class UserRole(
    val key: String,
    val displayName: String,
    val shortLabel: String
) {
    /** Cliente: contrata servicios y realiza seguimiento. */
    CLIENT(key = "client", displayName = "Cliente", shortLabel = "Cliente"),

    /** Técnico: atiende órdenes de servicio en campo y gestiona inventario. */
    TECHNICIAN(key = "technician", displayName = "Técnico", shortLabel = "Técnico"),

    /** Administrador: acceso total a analítica, usuarios e inventario. */
    ADMIN(key = "admin", displayName = "Administrador", shortLabel = "Admin");

    /** Verdadero si el rol tiene permisos de gestión de inventario. */
    val canManageInventory: Boolean
        get() = this == ADMIN || this == TECHNICIAN

    companion object {
        /**
         * Email del admin de plataforma. Single source of truth para
         * la regla de "quien es admin al registrarse".
         */
        const val PLATFORM_ADMIN_EMAIL = "alex.daniel50904@gmail.com"

        /**
         * Resuelve el rol desde un email según las reglas de registro público.
         */
        fun fromEmail(email: String): UserRole =
            if (email.equals(PLATFORM_ADMIN_EMAIL, ignoreCase = true)) ADMIN else CLIENT

        /**
         * Resuelve el rol desde la clave persistida en RTDB (`"client"`, `"technician"`,
         * `"admin"`), ignorando mayúsculas/minúsculas. Si no coincide o es null,
         * devuelve [CLIENT] por principio de mínimo privilegio.
         */
        fun fromKey(key: String?): UserRole = when (key?.trim()?.lowercase()) {
            "admin" -> ADMIN
            "technician" -> TECHNICIAN
            "client" -> CLIENT
            else -> CLIENT
        }
    }
}