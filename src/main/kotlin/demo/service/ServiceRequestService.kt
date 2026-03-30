package demo.service

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule
import demo.domain.RequestStatus
import demo.domain.ServiceRequest
import demo.repository.ServiceRequestRepository
import org.slf4j.LoggerFactory
import org.slf4j.MDC
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.util.*

/**
 * Сервис управления заявками на обслуживание.
 *
 * Обрабатывает жизненный цикл заявок от создания до завершения.
 * Координирует взаимодействие с лимитами и демо-передатчиком.
 *
 * Жизненный цикл заявки:
 * 1. NEW -> VALIDATING -> ENRICHING -> READY_TO_SEND
 * 2. READY_TO_SEND -> WAITING_DAILY_LIMIT или SENDING
 * 3. SENDING -> SENT или SEND_FAILED
 */
@Service
class ServiceRequestService(
    private val serviceRequestRepository: ServiceRequestRepository,
    private val businessClockService: BusinessClockService,
    private val dailyLimitService: DailyLimitService,
    private val demoTransferService: DemoTransferService,
) {
    companion object {
        private val logger = LoggerFactory.getLogger(ServiceRequestService::class.java)
        private val objectMapper = ObjectMapper().apply { registerModule(JavaTimeModule()) }
    }

    /**
     * Создаёт одну заявку.
     *
     * @param flowType Тип потока
     * @param payload Дополнительные данные (nullable)
     * @return Созданная заявка
     */
    @Transactional
    fun createRequest(
        flowType: String,
        payload: String? = null,
    ): ServiceRequest {
        val businessDate = businessClockService.getCurrentDate()
        val externalId = generateExternalId()

        val request =
            ServiceRequest(
                externalId = externalId,
                flowType = flowType,
                status = RequestStatus.NEW,
                payload = payload,
                sendAttempts = 0,
                createdAt = LocalDateTime.now(),
                updatedAt = LocalDateTime.now(),
                businessDate = businessDate,
            )

        val saved = serviceRequestRepository.save(request)

        logger.info(
            "REQUEST_CREATED: id={}, externalId={}, flowType={}, businessDate={}",
            saved.id,
            saved.externalId,
            saved.flowType,
            saved.businessDate,
        )

        return saved
    }

    /**
     * Создаёт пакет заявок (batch).
     *
     * @param count Количество заявок
     * @param flowType Тип потока
     * @return Список созданных заявок
     */
    @Transactional
    fun createBatch(
        count: Int,
        flowType: String,
    ): List<ServiceRequest> {
        val businessDate = businessClockService.getCurrentDate()

        logger.info(
            "DEMO_BATCH_CREATED: count={}, flowType={}, businessDate={}",
            count,
            flowType,
            businessDate,
        )

        val requests =
            (1..count).map { index ->
                ServiceRequest(
                    externalId = generateExternalId(),
                    flowType = flowType,
                    status = RequestStatus.NEW,
                    payload = createDefaultPayload(index),
                    sendAttempts = 0,
                    createdAt = LocalDateTime.now(),
                    updatedAt = LocalDateTime.now(),
                    businessDate = businessDate,
                )
            }

        val saved = serviceRequestRepository.saveAll(requests)

        logger.info("DEMO_BATCH_CREATED: Создано {} заявок типа {}", count, flowType)

        return saved
    }

    /**
     * Обрабатывает заявку: выполняет демо-передачу.
     *
     * @param requestId Идентификатор заявки
     */
    @Transactional
    fun processRequest(requestId: UUID) {
        val request =
            serviceRequestRepository.findById(requestId).orElse(null) ?: run {
                logger.warn("Заявка не найдена: {}", requestId)
                return
            }

        // Устанавливаем MDC для логирования
        MDC.put("requestId", requestId.toString())
        MDC.put("flowType", request.flowType)

        try {
            // Увеличиваем счётчик попыток
            serviceRequestRepository.incrementSendAttempts(requestId)
            request.sendAttempts++

            // Выполняем демо-передачу
            val result = demoTransferService.executeTransfer(requestId, request.flowType)

            if (result.success) {
                // Успех - просто обновляем статус
                serviceRequestRepository.updateStatus(requestId, RequestStatus.SENT, null)
                logger.info("Заявка успешно обработана: {}", requestId)
            } else {
                // Ошибка - освобождаем слот и обновляем статус
                dailyLimitService.releaseSlot(request.flowType)
                serviceRequestRepository.updateStatus(
                    requestId,
                    RequestStatus.SEND_FAILED,
                    result.errorMessage,
                )
                logger.error("Ошибка обработки заявки {}: {}", requestId, result.errorMessage)
            }
        } finally {
            MDC.clear()
        }
    }

    /**
     * Переводит заявку в статус READY_TO_SEND.
     *
     * @param requestId Идентификатор заявки
     */
    @Transactional
    fun markReadyToSend(requestId: UUID) {
        serviceRequestRepository.updateStatus(requestId, RequestStatus.READY_TO_SEND, null)
        logger.debug("Заявка {} переведена в статус READY_TO_SEND", requestId)
    }

    /**
     * Переводит заявку в статус SENDING (слот получен).
     *
     * @param requestId Идентификатор заявки
     */
    @Transactional
    fun markSending(requestId: UUID) {
        serviceRequestRepository.updateStatus(requestId, RequestStatus.SENDING, null)
        logger.debug("Заявка {} переведена в статус SENDING", requestId)
    }

    /**
     * Переводит заявку в статус WAITING_DAILY_LIMIT.
     *
     * @param requestId Идентификатор заявки
     */
    @Transactional
    fun markWaitingLimit(requestId: UUID) {
        serviceRequestRepository.updateStatus(requestId, RequestStatus.WAITING_DAILY_LIMIT, null)
        logger.debug("Заявка {} ожидает слот в лимите", requestId)
    }

    /**
     * Массово переводит заявки из статуса NEW в READY_TO_SEND.
     *
     * Имитирует завершение процесса валидации и обогащения данных.
     * Все заявки со статусом NEW становятся доступными для обработки планировщиком.
     *
     * **Бизнес-контекст:**
     * В реальной системе этот переход происходит после завершения:
     * - Валидации ипотечного досье
     * - Обогащения недостающими документами
     * - Проверки соответствия требованиям госорганов
     *
     * @return Количество обновлённых заявок
     */
    @Transactional
    fun markNewRequestsAsReady(): Int {
        val updated = serviceRequestRepository.markNewRequestsAsReady()
        logger.info("Переведено {} заявок из NEW в READY_TO_SEND", updated)
        return updated
    }

    /**
     * Получает заявки для обработки.
     *
     * @param status Статус для поиска
     * @param limit Максимальное количество
     * @return Список заявок
     */
    @Transactional(readOnly = true)
    fun getRequestsForProcessing(
        status: RequestStatus,
        limit: Int,
    ): List<ServiceRequest> = serviceRequestRepository.findByStatus(status, PageRequest.of(0, limit))

    /**
     * Получает заявку по ID.
     *
     * @param requestId Идентификатор заявки
     * @return Заявка или null
     */
    @Transactional(readOnly = true)
    fun getRequest(requestId: UUID): ServiceRequest? = serviceRequestRepository.findById(requestId).orElse(null)

    /**
     * Получает статистику по заявкам.
     *
     * @return Map со статистикой
     */
    @Transactional(readOnly = true)
    fun getStatistics(): Map<String, Long> =
        RequestStatus.entries.associate { status ->
            status.name to serviceRequestRepository.countByStatus(status)
        }

    /**
     * Генерирует внешний идентификатор.
     */
    private fun generateExternalId(): String = "DEMO-${UUID.randomUUID()}"

    /**
     * Создаёт дефолтный payload для заявки.
     */
    private fun createDefaultPayload(index: Int): String =
        try {
            objectMapper.writeValueAsString(
                mapOf(
                    "batchIndex" to index,
                    "createdAt" to LocalDateTime.now().toString(),
                ),
            )
        } catch (e: Exception) {
            """{"batchIndex": $index}"""
        }
}
