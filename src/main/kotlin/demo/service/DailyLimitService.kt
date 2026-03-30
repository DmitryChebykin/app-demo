package demo.service

import demo.domain.DailyLimit
import demo.repository.AppToggleRepository
import demo.repository.DailyLimitRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Сервис управления дневными лимитами.
 *
 * Управляет ограничениями на количество заявок определённого типа,
 * которые могут быть обработаны за один бизнес-день.
 *
 * Особенности:
 * - Pre-increment логика: счётчик увеличивается ПЕРЕД обработкой
 * - Атомарные операции для корректной работы в multi-instance окружении
 * - Автоматическое создание лимитов при первом обращении
 */
@Service
class DailyLimitService(
    private val dailyLimitRepository: DailyLimitRepository,
    private val appToggleRepository: AppToggleRepository,
    private val businessClockService: BusinessClockService,
) {
    companion object {
        private val logger = LoggerFactory.getLogger(DailyLimitService::class.java)

        /** Префикс ключа для дефолтных лимитов */
        private const val DEFAULT_LIMIT_PREFIX = "daily.limit.default."
    }

    /**
     * Получает или создаёт лимит для указанной даты и типа потока.
     * Если лимит не существует, создаёт его с значением по умолчанию.
     *
     * @param date Дата лимита
     * @param flowType Тип потока
     * @return Объект DailyLimit
     */
    @Transactional
    fun getOrCreateLimit(
        date: LocalDate,
        flowType: String,
    ): DailyLimit {
        // Пытаемся найти существующий лимит
        var limit = dailyLimitRepository.findByLimitDateAndFlowType(date, flowType)

        if (limit == null) {
            // Создаём новый лимит с дефолтным значением
            val maxCount = getDefaultLimit(flowType)
            limit =
                DailyLimit(
                    limitDate = date,
                    flowType = flowType,
                    maxCount = maxCount,
                    successCount = 0,
                    createdAt = LocalDateTime.now(),
                    updatedAt = LocalDateTime.now(),
                )
            limit = dailyLimitRepository.save(limit)

            logger.info(
                "Создан новый дневной лимит: date={}, flowType={}, maxCount={}",
                date,
                flowType,
                maxCount,
            )
        }

        return limit
    }

    /**
     * Пытается получить слот в лимите (атомарная операция).
     * Увеличивает счётчик только если есть доступные слоты.
     *
     * Алгоритм:
     * 1. Проверяем существование лимита, создаём если нет
     * 2. Атомарно увеличиваем счётчик
     * 3. Возвращаем результат
     *
     * @param flowType Тип потока
     * @return true если слот получен успешно, false если лимит исчерпан
     */
    @Transactional
    fun acquireSlot(flowType: String): Boolean {
        val date = businessClockService.getCurrentDate()

        // Сначала проверяем/создаём лимит
        getOrCreateLimit(date, flowType)

        // Атомарно пытаемся получить слот
        val acquired = dailyLimitRepository.acquireSlot(date, flowType)

        val limit = dailyLimitRepository.findByLimitDateAndFlowType(date, flowType)

        if (acquired > 0) {
            logger.info(
                "LIMIT_SLOT_ACQUIRED: flowType={}, date={}, " +
                    "successCount={}, maxCount={}",
                flowType,
                date,
                limit?.successCount,
                limit?.maxCount,
            )
            return true
        } else {
            logger.warn(
                "LIMIT_EXHAUSTED: Не удалось получить слот, лимит исчерпан: flowType={}, date={}",
                flowType,
                date,
            )
            return false
        }
    }

    /**
     * Освобождает слот в лимите (при ошибке отправки).
     * Уменьшает счётчик только если он больше 0.
     *
     * @param flowType Тип потока
     */
    @Transactional
    fun releaseSlot(flowType: String) {
        val date = businessClockService.getCurrentDate()

        val released = dailyLimitRepository.releaseSlot(date, flowType)

        if (released > 0) {
            val limit = dailyLimitRepository.findByLimitDateAndFlowType(date, flowType)
            logger.info(
                "LIMIT_SLOT_RELEASED: flowType={}, date={}, " +
                    "successCount={}, maxCount={}",
                flowType,
                date,
                limit?.successCount,
                limit?.maxCount,
            )
        }
    }

    /**
     * Получает информацию о текущем лимите.
     *
     * @param flowType Тип потока
     * @return Информация о лимите или null
     */
    @Transactional(readOnly = true)
    fun getLimitInfo(flowType: String): DailyLimit? {
        val date = businessClockService.getCurrentDate()
        return dailyLimitRepository.findByLimitDateAndFlowType(date, flowType)
    }

    /**
     * Получает все лимиты на текущую бизнес-дату.
     *
     * @return Список лимитов
     */
    @Transactional(readOnly = true)
    fun getAllLimitsForCurrentDate(): List<DailyLimit> {
        val date = businessClockService.getCurrentDate()
        return dailyLimitRepository.findByLimitDate(date)
    }

    /**
     * Проверяет, доступен ли слот в лимите.
     *
     * @param flowType Тип потока
     * @return true если слот доступен
     */
    @Transactional(readOnly = true)
    fun hasAvailableSlot(flowType: String): Boolean {
        val date = businessClockService.getCurrentDate()
        val limit = dailyLimitRepository.findByLimitDateAndFlowType(date, flowType)
        return limit?.hasAvailableSlot() ?: true
    }

    /**
     * Получает дефолтное значение лимита из конфигурации.
     *
     * @param flowType Тип потока
     * @return Дефолтное значение (300 для ZIP_UPLOAD, 100 для остальных)
     */
    private fun getDefaultLimit(flowType: String): Int {
        val key = DEFAULT_LIMIT_PREFIX + flowType
        val defaultKey = DEFAULT_LIMIT_PREFIX + "DEFAULT"

        return try {
            appToggleRepository.findByToggleKey(key)?.toggleValue?.toIntOrNull()
                ?: appToggleRepository.findByToggleKey(defaultKey)?.toggleValue?.toIntOrNull()
                ?: 100 // Финальный fallback
        } catch (e: Exception) {
            logger.warn("Ошибка чтения дефолтного лимита для flowType={}, используем 100", flowType)
            100
        }
    }

    fun saveLimit(flowType: String, i: Int) {
        val date = businessClockService.getCurrentDate()
        val limit = getOrCreateLimit(date, flowType)
        limit.maxCount = i
        dailyLimitRepository.save(limit)
        logger.info("Сохранен лимит: date={}, flowType={}, maxCount={}", date, flowType, i)
        }
}
