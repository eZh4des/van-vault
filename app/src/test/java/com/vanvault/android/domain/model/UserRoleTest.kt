package com.vanvault.android.domain.model

import org.junit.Assert.*
import org.junit.Test

/**
 * Tests unitarios para [UserRole] (modelo de 3 roles: CLIENT, TECHNICIAN, ADMIN).
 *
 * Cubre:
 *  - [UserRole.fromEmail] (retrocompatibilidad con registro público)
 *  - [UserRole.fromKey] (case-insensitive, null, vacío y desconocido)
 *  - [UserRole.canManageInventory] por rol
 *  - Keys, display names y short labels consistentes
 *  - Constante [UserRole.PLATFORM_ADMIN_EMAIL]
 */
class UserRoleTest {

    @Test
    fun `fromEmail returns ADMIN for the platform admin email`() {
        val role = UserRole.fromEmail(UserRole.PLATFORM_ADMIN_EMAIL)
        assertEquals(UserRole.ADMIN, role)
    }

    @Test
    fun `fromEmail returns ADMIN regardless of email case`() {
        val lower = UserRole.fromEmail("alex.daniel50904@gmail.com")
        val upper = UserRole.fromEmail("ALEX.DANIEL50904@GMAIL.COM")
        val mixed = UserRole.fromEmail("Alex.Daniel50904@Gmail.Com")

        assertEquals(UserRole.ADMIN, lower)
        assertEquals(UserRole.ADMIN, upper)
        assertEquals(UserRole.ADMIN, mixed)
    }

    @Test
    fun `fromEmail returns CLIENT for any other email`() {
        val role1 = UserRole.fromEmail("cliente@ejemplo.com")
        val role2 = UserRole.fromEmail("user@gmail.com")
        val role3 = UserRole.fromEmail("user@outlook.com")

        assertEquals(UserRole.CLIENT, role1)
        assertEquals(UserRole.CLIENT, role2)
        assertEquals(UserRole.CLIENT, role3)
    }

    @Test
    fun `fromEmail returns CLIENT for similar but different email`() {
        val role1 = UserRole.fromEmail("alex.daniel50905@gmail.com")
        val role2 = UserRole.fromEmail("alex.daniel50904@hotmail.com")
        val role3 = UserRole.fromEmail("alex.daniel50904")

        assertEquals(UserRole.CLIENT, role1)
        assertEquals(UserRole.CLIENT, role2)
        assertEquals(UserRole.CLIENT, role3)
    }

    @Test
    fun `fromEmail returns CLIENT for empty string`() {
        val role = UserRole.fromEmail("")
        assertEquals(UserRole.CLIENT, role)
    }

    @Test
    fun `fromKey resolves all 3 roles case-insensitively`() {
        assertEquals(UserRole.CLIENT, UserRole.fromKey("client"))
        assertEquals(UserRole.CLIENT, UserRole.fromKey("CLIENT"))
        assertEquals(UserRole.TECHNICIAN, UserRole.fromKey("technician"))
        assertEquals(UserRole.TECHNICIAN, UserRole.fromKey("TECHNICIAN"))
        assertEquals(UserRole.TECHNICIAN, UserRole.fromKey("  Technician  "))
        assertEquals(UserRole.ADMIN, UserRole.fromKey("admin"))
        assertEquals(UserRole.ADMIN, UserRole.fromKey("ADMIN"))
    }

    @Test
    fun `fromKey defaults to CLIENT for null empty or unknown values`() {
        assertEquals(UserRole.CLIENT, UserRole.fromKey(null))
        assertEquals(UserRole.CLIENT, UserRole.fromKey(""))
        assertEquals(UserRole.CLIENT, UserRole.fromKey("   "))
        assertEquals(UserRole.CLIENT, UserRole.fromKey("superadmin"))
    }

    @Test
    fun `canManageInventory is true for ADMIN and TECHNICIAN and false for CLIENT`() {
        assertTrue(UserRole.ADMIN.canManageInventory)
        assertTrue(UserRole.TECHNICIAN.canManageInventory)
        assertFalse(UserRole.CLIENT.canManageInventory)
    }

    @Test
    fun `keys match expected RTDB values`() {
        assertEquals("client", UserRole.CLIENT.key)
        assertEquals("technician", UserRole.TECHNICIAN.key)
        assertEquals("admin", UserRole.ADMIN.key)
    }

    @Test
    fun `ADMIN displayName is Administrador`() {
        assertEquals("Administrador", UserRole.ADMIN.displayName)
    }

    @Test
    fun `TECHNICIAN displayName is Tecnico`() {
        assertEquals("Técnico", UserRole.TECHNICIAN.displayName)
    }

    @Test
    fun `CLIENT displayName is Cliente`() {
        assertEquals("Cliente", UserRole.CLIENT.displayName)
    }

    @Test
    fun `shortLabels are non-empty for all 3 roles`() {
        assertTrue(UserRole.ADMIN.shortLabel.isNotBlank())
        assertTrue(UserRole.TECHNICIAN.shortLabel.isNotBlank())
        assertTrue(UserRole.CLIENT.shortLabel.isNotBlank())
    }

    @Test
    fun `platform admin email constant matches expected value`() {
        assertEquals("alex.daniel50904@gmail.com", UserRole.PLATFORM_ADMIN_EMAIL)
    }

    @Test
    fun `role enum has exactly 3 values`() {
        assertEquals(3, UserRole.entries.size)
        assertEquals(
            listOf(UserRole.CLIENT, UserRole.TECHNICIAN, UserRole.ADMIN),
            UserRole.entries.toList()
        )
    }
}
