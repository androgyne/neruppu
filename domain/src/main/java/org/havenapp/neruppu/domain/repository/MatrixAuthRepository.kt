package org.havenapp.neruppu.domain.repository

import org.havenapp.neruppu.domain.model.MatrixLoginSession
import org.havenapp.neruppu.domain.model.MatrixRoom

interface MatrixAuthRepository {
    suspend fun login(homeserverUrl: String, username: String, password: String): Result<MatrixLoginSession>
    suspend fun joinedRooms(homeserverUrl: String, accessToken: String): Result<List<MatrixRoom>>
    suspend fun createRoom(homeserverUrl: String, accessToken: String, name: String): Result<MatrixRoom>
    suspend fun inviteUser(homeserverUrl: String, accessToken: String, roomId: String, userId: String): Result<Unit>
    suspend fun logout(homeserverUrl: String, accessToken: String): Result<Unit>
}
