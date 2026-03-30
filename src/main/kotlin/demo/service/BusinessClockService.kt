package demo.service

import demo.domain.BusinessClock
import demo.repository.BusinessClockRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

/**
 * Сервис управления бизнес-часами.
 *
 * Управляет текущей бизнес-датой, которая используется вместо системного времени.
 * Предоставляет API для получения, установки, сдвига и сброса бизнес-даты.
 *
 * Важно: приложение НЕ использует System date напрямую - только через этот сервис.
 */
@Service
class BusinessClockService(
    private val businessClockRepository: BusinessClockRepository,
) {
    companion object {
        private val logger = LoggerFactory.getLogger(BusinessClockService::class.java)
    }

    /**
     * Получает текущую бизнес-дату.
     * Если бизнес-часы не инициализированы, создаёт их с текущей датой.
     *
     * @return Текущая бизнес-дата
     */
    @Transactional
    fun getCurrentDate(): LocalDate {
        var clock = businessClockRepository.getCurrentBusinessDate()

        // Инициализация если не существует
        if (clock == null) {
            logger.info("Бизнес-часы не инициализированы, создаём с текущей датой")
            clock = businessClockRepository.save(BusinessClock())
            logger.info("BUSINESS_DATE_CHANGED: Бизнес-дата инициализирована: {}", clock.flowDate)
        }

        return clock.flowDate
    }

    /**
     * Получает текущую бизнес-дату в виде строки (формат YYYY-MM-DD).
     *
     * @return Бизнес-дата строкой
     */
    @Transactional(readOnly = true)
    fun getCurrentDateString(): String = getCurrentDate().toString()

    /**
     * Получает полную информацию о бизнес-часах.
     *
     * @return Объект BusinessClock
     */
    @Transactional(readOnly = true)
    fun getBusinessClock(): BusinessClock {
        var clock = businessClockRepository.getCurrentBusinessDate()

        if (clock == null) {
            clock = businessClockRepository.save(BusinessClock())
            logger.info("BUSINESS_DATE_CHANGED: Бизнес-дата инициализирована: {}", clock.flowDate)
        }

        return clock
    }

    /**
     * Устанавливает новую бизнес-дату.
     *
     * @param newDate Новая бизнес-дата
     */
    @Transactional
    fun setDate(newDate: LocalDate) {
        val oldDate = getCurrentDate()
        businessClockRepository.setBusinessDate(newDate)
        logger.info("BUSINESS_DATE_CHANGED: Бизнес-дата изменена с {} на {}", oldDate, newDate)
    }

    /**
     * Сдвигает бизнес-дату вперёд на указанное количество дней.
     *
     * @param days Количество дней для сдвига
     */
    @Transactional
    fun shiftForward(days: Long) {
        val oldDate = getCurrentDate()
        val newDate = oldDate.plusDays(days)
        businessClockRepository.shiftBusinessDateForward(days)
        logger.info(
            "BUSINESS_DATE_CHANGED: Бизнес-дата сдвинута с {} на {} (сдвиг: {} дней)",
            oldDate,
            newDate,
            days,
        )
    }

    /**
     * Сбрасывает бизнес-дату на текущую системную дату.
     */
    @Transactional
    fun reset() {
        val oldDate = getCurrentDate()
        val systemDate = LocalDate.now()
        businessClockRepository.resetBusinessDate()
        logger.info(
            "BUSINESS_DATE_CHANGED: Бизнес-дата сброшена с {} на {} (системная дата)",
            oldDate,
            systemDate,
        )
    }
}
