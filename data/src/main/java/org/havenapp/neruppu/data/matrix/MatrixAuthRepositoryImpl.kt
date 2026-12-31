package org.havenapp.neruppu.data.matrix

import org.havenapp.neruppu.domain.model.MatrixLoginSession
import org.havenapp.neruppu.domain.model.MatrixRoom
import org.havenapp.neruppu.domain.repository.MatrixAuthRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MatrixAuthRepositoryImpl @Inject constructor(
    private val apiClient: MatrixApiClient
) : MatrixAuthRepository {
    override suspend fun login(homeserverUrl: String, username: String, password: String): Result<MatrixLoginSession> =
        apiClient.login(homeserverUrl, username, password)

    override suspend fun joinedRooms(homeserverUrl: String, accessToken: String): Result<List<MatrixRoom>> =
        apiClient.joinedRooms(homeserverUrl, accessToken)

    override suspend fun createRoom(homeserverUrl: String, accessToken: String, name: String): Result<MatrixRoom> =
        apiClient.createRoom(homeserverUrl, accessToken, name)

    override suspend fun inviteUser(homeserverUrl: String, accessToken: String, roomId: String, userId: String): Result<Unit> =
        apiClient.inviteUser(homeserverUrl, accessToken, roomId, userId)

    override suspend fun logout(homeserverUrl: String, accessToken: String): Result<Unit> =
        apiClient.logout(homeserverUrl, accessToken)
}
