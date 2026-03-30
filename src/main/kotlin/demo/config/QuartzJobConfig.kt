package demo.config

import demo.scheduler.LimitMonitoringJob
import demo.scheduler.RequestProcessingJob
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.quartz.JobDetailFactoryBean
import org.springframework.scheduling.quartz.SimpleTriggerFactoryBean

/**
 * Конфигурация Quartz Scheduler.
 *
 * Настраивает job-и и trigger-ы для:
 * - Периодической обработки заявок
 * - Мониторинга дневных лимитов
 */
@Configuration
class QuartzJobConfig(
    @Value("\${demo.scheduler.request-processing-interval-ms:10000}")
    private val requestProcessingIntervalMs: Long,
    @Value("\${demo.scheduler.limit-monitoring-interval-ms:60000}")
    private val limitMonitoringIntervalMs: Long,
) {
    /**
     * Job для обработки заявок.
     */
    @Bean
    fun requestProcessingJobDetail(): JobDetailFactoryBean {
        val jobDetailFactoryBean = JobDetailFactoryBean()
        jobDetailFactoryBean.setJobClass(RequestProcessingJob::class.java)
        jobDetailFactoryBean.setName("RequestProcessingJob")
        jobDetailFactoryBean.setDurability(true)
        return jobDetailFactoryBean
    }

    /**
     * Trigger для периодического запуска обработки заявок.
     */
    @Bean
    fun requestProcessingTrigger(
        @Qualifier("requestProcessingJobDetail") jobDetail: org.quartz.JobDetail,
    ): SimpleTriggerFactoryBean {
        val triggerFactoryBean = SimpleTriggerFactoryBean()
        triggerFactoryBean.setName("RequestProcessingTrigger")
        triggerFactoryBean.setJobDetail(jobDetail)
        triggerFactoryBean.setStartDelay(5000L) // Задержка первого запуска (5 сек)
        triggerFactoryBean.setRepeatInterval(requestProcessingIntervalMs)
        triggerFactoryBean.setRepeatCount(-1)
        return triggerFactoryBean
    }

    /**
     * Job для мониторинга лимитов.
     */
    @Bean
    fun limitMonitoringJobDetail(): JobDetailFactoryBean {
        val jobDetailFactoryBean = JobDetailFactoryBean()
        jobDetailFactoryBean.setJobClass(LimitMonitoringJob::class.java)
        jobDetailFactoryBean.setName("LimitMonitoringJob")
        jobDetailFactoryBean.setDurability(true)
        return jobDetailFactoryBean
    }

    /**
     * Trigger для периодического мониторинга лимитов.
     */
    @Bean
    fun limitMonitoringTrigger(
        @Qualifier("limitMonitoringJobDetail") jobDetail: org.quartz.JobDetail,
    ): SimpleTriggerFactoryBean {
        val triggerFactoryBean = SimpleTriggerFactoryBean()
        triggerFactoryBean.setName("LimitMonitoringTrigger")
        triggerFactoryBean.setJobDetail(jobDetail)
        triggerFactoryBean.setStartDelay(10000L) // Задержка первого запуска (10 сек)
        triggerFactoryBean.setRepeatInterval(limitMonitoringIntervalMs)
        triggerFactoryBean.setRepeatCount(-1)
        return triggerFactoryBean
    }
}
