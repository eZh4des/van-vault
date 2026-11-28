package com.vanvault.android.ui.theme

import androidx.compose.ui.unit.dp

/**
 * Tokens de espaciado y dimensiones basados en la retícula de 8dp de Material 3
 * (con micro-espaciado de 4dp para detalles finos).
 *
 * Cumple auditoría:
 *  - Item 02: Retícula Espacial y Zonas Seguras (Grid de 8dp)
 *  - Item 15: Tamaño Mínimo de Objetivos Táctiles (48dp)
 */
object Dimens {
    /** Padding exterior para pantallas de autenticación y formularios completos. */
    val ScreenPadding = 24.dp

    /** Padding horizontal para listas, dashboards y configuración. */
    val HorizontalPadding = 16.dp

    /** Padding interno estándar de tarjetas y contenedores. */
    val CardPadding = 16.dp

    /** Separación vertical entre campos de formulario. */
    val FieldGap = 16.dp

    /** Separación vertical entre secciones principales. */
    val SectionGap = 24.dp

    /** Separación estándar entre elementos adyacentes y objetivos táctiles (mín. 8dp). */
    val ItemGap = 8.dp

    /** Separación entre tarjetas o grupos compactos. */
    val CardGap = 12.dp

    /** Micro-espaciado de 4dp (mitad de la unidad base de 8dp). */
    val MicroGap = 4.dp

    /** Altura estándar para botones primarios de formulario. */
    val ButtonHeight = 56.dp

    /** Área táctil mínima WCAG 2.2 AA (48dp x 48dp). */
    val MinTouchTarget = 48.dp

    /** Tamaño estándar de íconos vectoriales Material (24dp). */
    val IconSize = 24.dp

    /** Tamaño estándar del logotipo de marca. */
    val LogoSize = 64.dp

    /** Diámetro para avatares grandes (perfil de usuario). */
    val AvatarLarge = 80.dp

    /** Diámetro para avatares o badges circulares medianos. */
    val AvatarMedium = 40.dp
}
