package com.itpens.kiossku.domain.use_case

import com.itpens.kiossku.data.model.user.UpdateUserDto
import com.itpens.kiossku.domain.SessionManager
import com.itpens.kiossku.domain.apiresponse.ApiResponse
import com.itpens.kiossku.domain.repo_interface.IUserRepository
import javax.inject.Inject

class UpdateUserUseCase @Inject constructor(
    private val userRepository : IUserRepository,
    private val sessionManager : SessionManager
) {
    suspend operator fun invoke(
        userNewData : UpdateUserDto
    ) : ApiResponse<Nothing>{
        val userId = sessionManager.getUserId()
            ?: return ApiResponse.Failure()

        return userRepository.updateUser(
            userId = userId,
            userNewData = userNewData,
        )
    }
}
