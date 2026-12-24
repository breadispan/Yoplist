package com.yoplist.app.data.repository

/**
 * Resultado explícito de una operación de escritura sobre el repositorio.
 *
 * Permite que la UI distinga entre:
 * - [Success]: la escritura se confirmó en la base de datos.
 * - [Rejected]: la operación fue descartada por reglas de negocio (p. ej. la lista ya no está activa).
 * - [Failure]: ocurrió un error inesperado de persistencia.
 */
sealed interface OperationResult {
    data object Success : OperationResult
    data object Rejected : OperationResult
    data class Failure(val cause: Throwable) : OperationResult
}