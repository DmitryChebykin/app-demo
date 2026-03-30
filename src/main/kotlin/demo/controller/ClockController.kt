package demo.controller

import demo.service.BusinessClockService
import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate

/**
 * REST контроллер для управления бизнес-часами.
 *
 * Предоставляет API для:
 * - Получения текущей бизнес-даты
 * - Установки новой бизнес-даты
 * - Сдвига даты вперёд
 * - Сброса на системную дату
 */
@RestController
@RequestMapping("/api/v1/demo/clock")
class ClockController(
    private val businessClockService: BusinessClockService,
) {
    /**
     * Получает текущую бизнес-дату.
     *
     * @return Информация о текущей бизнес-дате
     */
    @GetMapping
    fun getCurrentDate(): ResponseEntity<Map<String, Any>> {
        val clock = businessClockService.getBusinessClock()

        return ResponseEntity.ok(
            mapOf(
                "currentDate" to clock.flowDate.toString(),
                "updatedAt" to clock.updatedAt.toString(),
                "message" to "Текущая бизнес-дата",
            ),
        )
    }

    /**
     * Устанавливает новую бизнес-дату.
     *
     * @param request Запрос с новой датой
     * @return Результат установки
     */
    @PostMapping("/set")
    fun setDate(
        @RequestBody request: SetDateRequest,
    ): ResponseEntity<Map<String, Any>> {
        businessClockService.setDate(request.date)

        return ResponseEntity.ok(
            mapOf(
                "success" to true,
                "newDate" to request.date.toString(),
                "message" to "Бизнес-дата изменена на ${request.date}",
            ),
        )
    }

    /**
     * Сдвигает бизнес-дату вперёд на указанное количество дней.
     *
     * @param request Запрос с количеством дней
     * @return Результат сдвига
     */
    @PostMapping("/shift-forward")
    fun shiftForward(
        @RequestBody request: ShiftForwardRequest,
    ): ResponseEntity<Map<String, Any>> {
        val oldDate = businessClockService.getCurrentDate()
        businessClockService.shiftForward(request.days.toLong())
        val newDate = businessClockService.getCurrentDate()

        return ResponseEntity.ok(
            mapOf(
                "success" to true,
                "oldDate" to oldDate.toString(),
                "newDate" to newDate.toString(),
                "shiftedDays" to request.days,
                "message" to "Бизнес-дата сдвинута на ${request.days} дней",
            ),
        )
    }

    /**
     * Сбрасывает бизнес-дату на текущую системную дату.
     *
     * @return Результат сброса
     */
    @PostMapping("/reset")
    fun reset(): ResponseEntity<Map<String, Any>> {
        val oldDate = businessClockService.getCurrentDate()
        businessClockService.reset()
        val newDate = businessClockService.getCurrentDate()

        return ResponseEntity.ok(
            mapOf(
                "success" to true,
                "oldDate" to oldDate.toString(),
                "newDate" to newDate.toString(),
                "message" to "Бизнес-дата сброшена на системную",
            ),
        )
    }
}

/**
 * Запрос на установку новой даты.
 */
data class SetDateRequest(
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    val date: LocalDate,
)

/**
 * Запрос на сдвиг даты вперёд.
 */
data class ShiftForwardRequest(
    val days: Int,
)
