package org.havenapp.neruppu.domain.model

data class MatrixLoginSession(
    val accessToken: String,
    val userId: String
)

data class MatrixRoom(
    val roomId: String,
    val displayName: String
)
