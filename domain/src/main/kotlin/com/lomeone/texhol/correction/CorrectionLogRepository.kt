package com.lomeone.texhol.correction

import org.springframework.data.jpa.repository.JpaRepository

interface CorrectionLogRepository : JpaRepository<CorrectionLog, Long>
