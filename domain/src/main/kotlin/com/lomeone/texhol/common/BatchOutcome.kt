package com.lomeone.texhol.common

/** 여러 명 추가의 결과. 같은 요청이 다시 오면 그대로 돌려주려고 문자열로 남긴다. */
data class BatchOutcome(
    val addedIds: List<Long>,
    val rejected: List<RejectedNickname>
) {
    /** [Nickname.normalize]를 거친 닉네임에는 탭과 줄바꿈이 없다. */
    fun encode(): String =
        (listOf(addedIds.joinToString(",")) + rejected.map { "${it.reason}\t${it.nickname}" }).joinToString("\n")

    companion object {
        fun decode(text: String): BatchOutcome {
            val lines = text.split("\n")
            return BatchOutcome(
                addedIds = lines.first().split(",").filter { it.isNotEmpty() }.map { it.toLong() },
                rejected = lines.drop(1).map {
                    val (reason, nickname) = it.split("\t", limit = 2)
                    RejectedNickname(nickname, NicknameRejection.valueOf(reason))
                }
            )
        }
    }
}

data class RejectedNickname(
    val nickname: String,
    val reason: NicknameRejection
)
