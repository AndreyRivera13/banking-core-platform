package co.com.banking.notification.config;

import co.com.banking.notification.model.gateways.NotificationRepository;
import co.com.banking.notification.usecase.SendNotificationUseCase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ApplicationConfig {

    @Bean
    public SendNotificationUseCase sendNotificationUseCase(
            NotificationRepository notificationRepository) {
        return new SendNotificationUseCase(notificationRepository);
    }
}
