package demo.config

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.quartz.QuartzProperties
import org.springframework.boot.autoconfigure.quartz.SchedulerFactoryBeanCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.net.InetAddress

@Configuration
class QuartzConfig {
    @Value("\${server.port}")
    private lateinit var serverPort: String

    @Autowired
    private lateinit var quartzProperties: QuartzProperties

    @Bean
    fun schedulerFactoryBeanCustomizer(): SchedulerFactoryBeanCustomizer =
        SchedulerFactoryBeanCustomizer { schedulerFactoryBean ->
            val instanceId =
                buildString {
                    append(InetAddress.getLocalHost().hostName)
                    append(":")
                    append(serverPort)
                    append(":")
                    append(System.currentTimeMillis())
                }

            quartzProperties.properties["org.quartz.scheduler.instanceId"] = instanceId
            schedulerFactoryBean.setQuartzProperties(quartzProperties.properties.toProperties())
        }
}
