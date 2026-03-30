package demo.scheduler

import demo.domain.RequestStatus
import demo.service.DailyLimitService
import demo.service.ServiceRequestService
import org.quartz.DisallowConcurrentExecution
import org.quartz.Job
import org.quartz.JobExecutionContext
import org.quartz.JobExecutionException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

/**
 * Quartz Job для обработки заявок.
 *
 * Периодически проверяет заявки в статусе READY_TO_SEND и WAITING_DAILY_LIMIT,
 * пытается получить слот в лимите и запускает обработку.
 *
 * Особенности:
 * - @DisallowConcurrentExecution: предотвращает параллельное выполнение
 * - Обрабатывает заявки пачками для эффективности
 * - Координирует работу с лимитами
 */
@Component
@DisallowConcurrentExecution
class RequestProcessingJob(
    private val serviceRequestService: ServiceRequestService,
    private val dailyLimitService: DailyLimitService,
) : Job {
    companion object {
        private val logger = LoggerFactory.getLogger(RequestProcessingJob::class.java)
        private const val BATCH_SIZE = 10
    }

    override fun execute(context: JobExecutionContext) {
        logger.debug("Запуск RequestProcessingJob...")

        try {
            // Шаг 1: Обрабатываем заявки в статусе WAITING_DAILY_LIMIT
            // Пробуем получить слот и перевести в SENDING
            processWaitingRequests()

            // Шаг 2: Обрабатываем заявки в статусе READY_TO_SEND
            // Пытаемся получить слот и запустить обработку
            processReadyRequests()
        } catch (e: Exception) {
            logger.error("Ошибка выполнения RequestProcessingJob: {}", e.message, e)
            throw JobExecutionException(e)
        }

        logger.debug("RequestProcessingJob завершён")
    }

    /**
     * Обрабатывает заявки, ожидающие слот в лимите.
     */
    private fun processWaitingRequests() {
        val waitingRequests =
            serviceRequestService.getRequestsForProcessing(
                RequestStatus.WAITING_DAILY_LIMIT,
                BATCH_SIZE,
            )

        if (waitingRequests.isNotEmpty()) {
            logger.info("Найдено {} заявок в статусе WAITING_DAILY_LIMIT", waitingRequests.size)

            for (request in waitingRequests) {
                val requestId = request.id ?: continue

                // Пытаемся получить слот
                val slotAcquired = dailyLimitService.acquireSlot(request.flowType)

                if (slotAcquired) {
                    // Слот получен - запускаем обработку
                    serviceRequestService.markSending(requestId)
                    serviceRequestService.processRequest(requestId)
                } else {
                    // Лимит всё ещё исчерпан
                    logger.debug("Лимит исчерпан для заявки {}, остаётся в WAITING_DAILY_LIMIT", requestId)
                }
            }
        }
    }

    /**
     * Обрабатывает заявки, готовые к отправке.
     */
    private fun processReadyRequests() {
        val readyRequests =
            serviceRequestService.getRequestsForProcessing(
                RequestStatus.READY_TO_SEND,
                BATCH_SIZE,
            )

        if (readyRequests.isNotEmpty()) {
            logger.info("Найдено {} заявок в статусе READY_TO_SEND", readyRequests.size)

            for (request in readyRequests) {
                val requestId = request.id ?: continue

                // Пытаемся получить слот
                val slotAcquired = dailyLimitService.acquireSlot(request.flowType)

                if (slotAcquired) {
                    // Слот получен - запускаем обработку
                    serviceRequestService.markSending(requestId)
                    serviceRequestService.processRequest(requestId)
                } else {
                    // Лимит исчерпан - переводим в ожидание
                    serviceRequestService.markWaitingLimit(requestId)
                    logger.info("Лимит исчерпан для заявки {}, переведена в WAITING_DAILY_LIMIT", requestId)
                }
            }
        }
    }
}
