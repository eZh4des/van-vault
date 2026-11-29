package com.vanvault.android.domain.usecase

import com.vanvault.android.domain.model.ColombianPhoneValidator
import com.vanvault.android.domain.model.UserProfile
import com.vanvault.android.domain.repository.UserRepository
import javax.inject.Inject

/**
 * Registra un usuario nuevo.
 *
 * Encapsula:
 *  - Validacion de formato de email (Gmail)
 *  - Validacion de fortaleza de contrasena (>=8, mayuscula, minuscula, numero)
 *  - Validacion de confirmacion de contrasena
 *  - Validacion de nombre no vacio
 *  - Llamada a [UserRepository.registerUser]
 *
 * Devuelve `Result.success(UserProfile)` si todo OK o
 * `Result.failure(IllegalArgumentException)` con mensaje legible si los inputs son invalidos.
 *
 * **Por que encapsular validacion aqui?**
 * - Cumple "Design by Contract" del Pragmatic Programmer.
 * - La UI solo necesita mostrar el error, no conoce las reglas.
 * - Facilita testing (mockeas el repo y verificas las validaciones).
 */
class RegisterUseCase @Inject constructor(
    private val repository: UserRepository
) {
    suspend operator fun invoke(
        name: String,
        email: String,
        password: String,
        confirmPassword: String,
        phone: String? = null
    ): Result<UserProfile> {
        // Validaciones tempranas (crash early)
        val vName = name.trim()
        if (vName.isBlank()) return Result.failure(IllegalArgumentException("El nombre es obligatorio"))
        if (vName.length < 3) return Result.failure(IllegalArgumentException("El nombre debe tener al menos 3 caracteres"))

        val vEmail = email.trim().lowercase()
        if (vEmail.isBlank()) return Result.failure(IllegalArgumentException("El correo electrónico es obligatorio"))
        if (!vEmail.matches(EMAIL_REGEX)) {
            return Result.failure(IllegalArgumentException(
                "El correo debe ser una dirección válida."
            ))
        }
        if (vEmail.length > 254) {
            return Result.failure(IllegalArgumentException("El correo electrónico es demasiado largo"))
        }

        if (password != confirmPassword) {
            return Result.failure(IllegalArgumentException("Las contraseñas no coinciden"))
        }
        if (!password.matches(PASSWORD_REGEX)) {
            return Result.failure(IllegalArgumentException(
                "La contraseña debe tener al menos 8 caracteres, una mayúscula, una minúscula y un número."
            ))
        }

        val phoneError = ColombianPhoneValidator.validateErrorMessage(phone)
        if (phoneError != null) {
            return Result.failure(IllegalArgumentException(phoneError))
        }
        val normalizedPhone = ColombianPhoneValidator.normalizeOrNull(phone)
            ?: return Result.failure(IllegalArgumentException("Teléfono colombiano inválido"))

        // Asignar rol segun la regla de negocio:
        //  - alex.daniel50904@gmail.com -> ADMIN
        //  - cualquier otro -> CLIENT
        val assignedRole = com.vanvault.android.domain.model.UserRole.fromEmail(vEmail)

        // Llamada al repo (encapsula Firebase)
        return repository.registerUser(
            email = vEmail,
            password = password,
            displayName = vName,
            phone = normalizedPhone,
            role = assignedRole
        )
    }

    companion object {
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        private val PASSWORD_REGEX = Regex("^(?=.*[0-9])(?=.*[a-z])(?=.*[A-Z]).{8,}$")
    }
}