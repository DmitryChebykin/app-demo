package demo.controller

import demo.service.BusinessClockService
import demo.service.DailyLimitService
import demo.service.DemoTransferService
import demo.service.ServiceRequestService
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.ResponseEntity
import org.springframework.validation.annotation.Validated
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * REST контроллер для demo-операций.
 *
 * Предоставляет API для:
 * - Создания batch-а заявок
 * - Получения статистики
 * - Управления лимитами
 * - Получения информации о системе
 */
@RestController
@RequestMapping("/api/v1/demo")
@Validated
class DemoController(
    private val serviceRequestService: ServiceRequestService,
    private val businessClockService: BusinessClockService,
    private val dailyLimitService: DailyLimitService,
    private val demoTransferService: DemoTransferService,
    @Value("\${demo.batch.max-size:200}")
    private val maxBatchSize: Int,
) {
    /**
     * Создаёт пакет заявок (batch).
     *
     * @param request Запрос с параметрами batch
     * @return Информация о созданных заявках
     */
    @PostMapping("/requests/batch")
    fun createBatch(
        @RequestBody @Validated request: BatchCreateRequest,
    ): ResponseEntity<Map<String, Any>> {
        // Проверка максимального размера batch
        if (request.count > maxBatchSize) {
            return ResponseEntity.badRequest().body(
                mapOf(
                    "success" to false,
                    "error" to "Превышен максимальный размер batch. Максимум: $maxBatchSize",
                    "requestedCount" to request.count,
                    "maxAllowed" to maxBatchSize,
                ),
            )
        }

        val businessDate = businessClockService.getCurrentDateString()
        val requests = serviceRequestService.createBatch(request.count, request.flowType)

        return ResponseEntity.ok(
            mapOf(
                "success" to true,
                "batchId" to "batch-${System.currentTimeMillis()}",
                "count" to requests.size,
                "flowType" to request.flowType,
                "businessDate" to businessDate,
                "requests" to
                    requests.map {
                        mapOf(
                            "id" to it.id,
                            "externalId" to it.externalId,
                            "status" to it.status.name,
                        )
                    },
                "message" to "Создано ${requests.size} заявок типа ${request.flowType}",
            ),
        )
    }

    /**
     * Массово переводит заявки из статуса NEW в READY_TO_SEND.
     *
     * Имитирует завершение процесса валидации и обогащения данных.
     * После вызова этого endpoint все заявки со статусом NEW станут
     * доступными для обработки планировщиком (статус READY_TO_SEND).
     *
     * **Бизнес-контекст:** В реальной системе этот переход происходит автоматически
     * после завершения валидации ипотечного досье и обогащения документами.
     * Этот метод предоставлен для демонстрационных целей.
     *
     * @return Информация о количестве обновлённых заявок
     */
    @PatchMapping("/requests/ready-all")
    fun markAllReady(): ResponseEntity<Map<String, Any>> {
        val updated = serviceRequestService.markNewRequestsAsReady()

        return ResponseEntity.ok(
            mapOf(
                "success" to true,
                "updatedCount" to updated,
                "message" to "Переведено $updated заявок из NEW в READY_TO_SEND",
            ),
        )
    }

    /**
     * Получает статистику по заявкам.
     *
     * @return Статистика по статусам
     */
    @GetMapping("/requests/stats")
    fun getStats(): ResponseEntity<Map<String, Any>> {
        val requestStats = serviceRequestService.getStatistics()
        val businessDate = businessClockService.getCurrentDateString()

        return ResponseEntity.ok(
            mapOf(
                "businessDate" to businessDate,
                "requestStatistics" to requestStats,
                "message" to "Статистика по заявкам",
            ),
        )
    }

    /**
     * Получает информацию о лимитах.
     *
     * @return Информация о лимитах
     */
    @GetMapping("/limits")
    fun getLimits(): ResponseEntity<Map<String, Any>> {
        val limits = dailyLimitService.getAllLimitsForCurrentDate()
        val businessDate = businessClockService.getCurrentDateString()

        return ResponseEntity.ok(
            mapOf(
                "businessDate" to businessDate,
                "limits" to
                    limits.map {
                        mapOf(
                            "flowType" to it.flowType,
                            "maxCount" to it.maxCount,
                            "successCount" to it.successCount,
                            "availableSlots" to (it.maxCount - it.successCount),
                            "usagePercent" to ((it.successCount.toDouble() / it.maxCount * 100).toInt()),
                        )
                    },
                "message" to "Информация о лимитах",
            ),
        )
    }

    /**
     * Получает информацию о лимите по типу потока.
     *
     * @param flowType Тип потока
     * @return Информация о лимите
     */
    @GetMapping("/limits/{flowType}")
    fun getLimit(
        @PathVariable flowType: String,
    ): ResponseEntity<Map<String, Any>> {
        val limit = dailyLimitService.getLimitInfo(flowType)
        val businessDate = businessClockService.getCurrentDateString()

        if (limit == null) {
            return ResponseEntity.ok(
                mapOf(
                    "businessDate" to businessDate,
                    "flowType" to flowType,
                    "exists" to false,
                    "message" to "Лимит для flowType=$flowType не найден",
                ),
            )
        }

        return ResponseEntity.ok(
            mapOf(
                "businessDate" to businessDate,
                "flowType" to limit.flowType,
                "exists" to true,
                "maxCount" to limit.maxCount,
                "successCount" to limit.successCount,
                "availableSlots" to (limit.maxCount - limit.successCount),
                "usagePercent" to ((limit.successCount.toDouble() / limit.maxCount * 100).toInt()),
                "message" to "Информация о лимите",
            ),
        )
    }

    /**
     * Получает настройки демо-передатчика.
     *
     * @return Настройки
     */
    @GetMapping("/transfer/stats")
    fun getTransferStats(): ResponseEntity<Map<String, Any>> =
        ResponseEntity.ok(
            mapOf(
                "transferSettings" to demoTransferService.getTransferStats(),
                "message" to "Настройки демо-передатчика",
            ),
        )

    /**
     * Получает общую информацию о системе.
     *
     * @return Информация о системе
     */
    @GetMapping("/info")
    fun getInfo(): ResponseEntity<Map<String, Any>> =
        ResponseEntity.ok(
            mapOf(
                "application" to "Demo Application",
                "version" to "1.0-SNAPSHOT",
                "description" to "Демо-приложение с обработкой заявок, лимитами и Quartz scheduler",
                "businessDate" to businessClockService.getCurrentDateString(),
                "batchMaxSize" to maxBatchSize,
                "endpoints" to
                    mapOf(
                        "POST /api/v1/demo/requests/batch" to "Создать batch заявок",
                        "PATCH /api/v1/demo/requests/ready-all" to "Перевести все NEW заявки в READY_TO_SEND",
                        "GET /api/v1/demo/requests/stats" to "Статистика по заявкам",
                        "GET /api/v1/demo/limits" to "Информация о всех лимитах",
                        "GET /api/v1/demo/limits/{flowType}" to "Информация о лимите",
                        "GET /api/v1/demo/transfer/stats" to "Настройки передатчика",
                        "GET /api/v1/demo/clock" to "Текущая бизнес-дата",
                        "POST /api/v1/demo/clock/set" to "Установить бизнес-дату",
                        "POST /api/v1/demo/clock/shift-forward" to "Сдвинуть дату вперёд",
                        "POST /api/v1/demo/clock/reset" to "Сбросить на системную дату",
                    ),
            ),
        )
}

/**
 * Запрос на создание batch заявок.
 *
 * @property count Количество заявок для создания
 * @property flowType Тип потока обработки
 */
data class BatchCreateRequest(
    @field:Min(1, message = "Минимальное количество заявок: 1")
    @field:Max(200, message = "Максимальное количество заявок: 200")
    val count: Int,
    @field:NotBlank(message = "Тип потока обязателен")
    val flowType: String,
)
