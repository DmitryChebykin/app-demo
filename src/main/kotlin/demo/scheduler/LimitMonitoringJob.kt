package demo.scheduler

import demo.service.BusinessClockService
import demo.service.DailyLimitService
import org.quartz.DisallowConcurrentExecution
import org.quartz.Job
import org.quartz.JobExecutionContext
import org.quartz.JobExecutionException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

/**
 * Quartz Job для мониторинга дневных лимитов.
 *
 * Периодически выводит информацию о текущем состоянии лимитов
 * для наблюдаемости и отладки.
 *
 * Особенности:
 * - @DisallowConcurrentExecution: предотвращает параллельное выполнение
 * - Только читает данные (не изменяет)
 * - Логирует состояние лимитов для мониторинга
 */
@Component
@DisallowConcurrentExecution
class LimitMonitoringJob(
    private val dailyLimitService: DailyLimitService,
    private val businessClockService: BusinessClockService,
) : Job {
    companion object {
        private val logger = LoggerFactory.getLogger(LimitMonitoringJob::class.java)
    }

    override fun execute(context: JobExecutionContext) {
        logger.debug("Запуск LimitMonitoringJob...")

        try {
            // Получаем текущую бизнес-дату
            val businessDate = businessClockService.getCurrentDate()

            // Получаем все лимиты на текущую дату
            val limits = dailyLimitService.getAllLimitsForCurrentDate()

            if (limits.isNotEmpty()) {
                logger.info("=== Мониторинг лимитов на {} ===", businessDate)

                for (limit in limits) {
                    val usagePercent = (limit.successCount.toDouble() / limit.maxCount * 100).toInt()
                    val availableSlots = limit.maxCount - limit.successCount

                    logger.info(
                        "  flowType={}: {}/{} ({}, доступно: {})",
                        limit.flowType,
                        limit.successCount,
                        limit.maxCount,
                        "$usagePercent%",
                        availableSlots,
                    )
                }

                logger.info("================================")
            } else {
                logger.debug("Нет активных лимитов на дату {}", businessDate)
            }
        } catch (e: Exception) {
            logger.error("Ошибка выполнения LimitMonitoringJob: {}", e.message, e)
            throw JobExecutionException(e)
        }

        logger.debug("LimitMonitoringJob завершён")
    }
}
