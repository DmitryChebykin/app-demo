package demo.service

import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.util.*
import java.util.concurrent.ThreadLocalRandom

/**
 * Сервис демо-передачи (эмулятор).
 *
 * Симулирует внешнюю передачу файлов (ZIP upload) без создания реальных файлов.
 * Все операции эмулируются через логирование.
 *
 * Особенности:
 * - Случайная продолжительность (5-45 секунд)
 * - Настраиваемая вероятность успеха
 * - Никаких реальных файлов не создаётся
 *
 * @property minDurationSeconds Минимальная продолжительность симуляции
 * @property maxDurationSeconds Максимальная продолжительность симуляции
 * @property successProbability Вероятность успеха (0.0 - 1.0)
 */
@Service
class DemoTransferService(
    @Value("\${demo.transfer.min-duration-seconds:5}")
    private val minDurationSeconds: Long = 5,
    @Value("\${demo.transfer.max-duration-seconds:45}")
    private val maxDurationSeconds: Long = 10,
    @Value("\${demo.transfer.success-probability:0.8}")
    private val successProbability: Double = 0.8,
) {
    companion object {
        private val logger = LoggerFactory.getLogger(DemoTransferService::class.java)
    }

    /**
     * Результат демо-передачи.
     */
    data class TransferResult(
        val success: Boolean,
        val requestId: UUID,
        val flowType: String,
        val durationSeconds: Long,
        val errorMessage: String? = null,
    )

    /**
     * Выполняет демо-передачу для указанной заявки.
     *
     * Процесс:
     * 1. Генерирует ZIP (симуляция, логируется)
     * 2. Ждёт случайное время (5-45 сек)
     * 3. Определяет результат (успех/неудача)
     *
     * @param requestId Идентификатор заявки
     * @param flowType Тип потока
     * @return Результат передачи
     */
    fun executeTransfer(
        requestId: UUID,
        flowType: String,
    ): TransferResult {
        val startTime = System.currentTimeMillis()

        // Генерируем случайную продолжительность
        val durationSeconds = ThreadLocalRandom.current().nextLong(minDurationSeconds, maxDurationSeconds + 1)

        // Этап 1: Симуляция генерации ZIP
        logger.info(
            "TRANSFER_STARTED: requestId={}, flowType={}, duration={}s",
            requestId,
            flowType,
            durationSeconds,
        )
        logger.info(
            "ZIP generated (simulated): requestId={}, flowType={}",
            requestId,
            flowType,
        )

        // Этап 2: Симуляция передачи (ожидание)
        try {
            Thread.sleep(durationSeconds * 1000)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            return TransferResult(
                success = false,
                requestId = requestId,
                flowType = flowType,
                durationSeconds = (System.currentTimeMillis() - startTime) / 1000,
                errorMessage = "Transfer interrupted",
            )
        }

        // Этап 3: Определение результата
        val success = ThreadLocalRandom.current().nextDouble() < successProbability

        val endTime = System.currentTimeMillis()
        val actualDuration = (endTime - startTime) / 1000

        if (success) {
            logger.info(
                "TRANSFER_SUCCESS: requestId={}, flowType={}, duration={}s",
                requestId,
                flowType,
                actualDuration,
            )
            logger.info(
                "TRANSFER_DURATION: requestId={}, duration={} seconds",
                requestId,
                actualDuration,
            )

            return TransferResult(
                success = true,
                requestId = requestId,
                flowType = flowType,
                durationSeconds = actualDuration,
            )
        } else {
            // Генерируем случайную ошибку
            val errorTypes =
                listOf(
                    "Simulated network timeout",
                    "Simulated connection refused",
                    "Simulated server error (503)",
                    "Simulated file validation error",
                    "Simulated authentication failure",
                )
            val errorMessage = errorTypes[ThreadLocalRandom.current().nextInt(errorTypes.size)]

            logger.error(
                "TRANSFER_FAILURE: requestId={}, flowType={}, duration={}s, error={}",
                requestId,
                flowType,
                actualDuration,
                errorMessage,
            )

            return TransferResult(
                success = false,
                requestId = requestId,
                flowType = flowType,
                durationSeconds = actualDuration,
                errorMessage = errorMessage,
            )
        }
    }

    /**
     * Возвращает статистику по эмулятору.
     *
     * @return Информация о текущих настройках
     */
    fun getTransferStats(): Map<String, Any> =
        mapOf(
            "minDurationSeconds" to minDurationSeconds,
            "maxDurationSeconds" to maxDurationSeconds,
            "successProbability" to successProbability,
        )
}
