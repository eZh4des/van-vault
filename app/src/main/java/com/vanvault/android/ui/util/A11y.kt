package com.vanvault.android.ui.util

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

/**
 * Modificadores de accesibilidad reutilizables (Item 17 de la auditoría — TalkBack).
 *
 * Usa `clearAndSetSemantics` cuando se provee una `description` explícita para
 * evitar anuncios duplicados (descripción personalizada + textos hijos), y
 * `semantics(mergeDescendants = true)` cuando se heredan las etiquetas de los hijos.
 */
object A11y {

    /**
     * Agrupa los descendientes en un solo nodo accesible.
     *
     * @param description Descripción consolidada del elemento. Si no es null,
     *   reemplaza la semántica de los hijos para evitar lectura doble en TalkBack.
     * @param state Estado actual ("Expandido", "Seleccionado", etc.).
     * @param role Rol semántico opcional (null para contenedores no accionables).
     */
    fun Modifier.merged(
        description: String? = null,
        state: String? = null,
        role: Role? = Role.Button
    ): Modifier = if (description != null) {
        clearAndSetSemantics {
            contentDescription = description
            state?.let { stateDescription = it }
            role?.let { this.role = it }
        }
    } else {
        semantics(mergeDescendants = true) {
            state?.let { stateDescription = it }
            role?.let { this.role = it }
        }
    }

    /**
     * Agrupa y marca un elemento como seleccionable/accionable.
     */
    fun Modifier.mergedAction(
        description: String? = null,
        state: String? = null,
        onClickLabel: String? = null,
        role: Role = Role.Button,
        onClick: () -> Unit
    ): Modifier = if (description != null) {
        clearAndSetSemantics {
            contentDescription = description
            state?.let { stateDescription = it }
            this.role = role
            this.onClick(label = onClickLabel) { onClick(); true }
        }
    } else {
        semantics(mergeDescendants = true) {
            state?.let { stateDescription = it }
            this.role = role
            this.onClick(label = onClickLabel) { onClick(); true }
        }
    }

    /**
     * Marca un elemento como puramente decorativo para que TalkBack lo ignore.
     */
    fun Modifier.decorative(): Modifier = clearAndSetSemantics { }
}
