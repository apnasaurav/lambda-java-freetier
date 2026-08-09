package com.apnasaurav.lambda;

import com.apnasaurav.lambda.controller.InfoController;
import com.apnasaurav.lambda.controller.ItemController;
import com.apnasaurav.lambda.repository.ItemRepository;
import com.apnasaurav.lambda.service.ItemService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Boots the real application context to prove every bean can actually be wired.
 *
 * <p>The slice tests mock their collaborators, so they cannot catch container
 * level mistakes such as an ambiguous constructor or a missing property. This
 * test does, while {@link DynamoDbClient} is mocked so no AWS call is made.</p>
 */
@SpringBootTest
class ApplicationContextTest {

    @Autowired
    private ApplicationContext context;

    @MockitoBean
    private DynamoDbClient dynamoDbClient;

    @Test
    void contextLoadsWithAllLayersWired() {
        assertNotNull(context.getBean(ItemController.class));
        assertNotNull(context.getBean(InfoController.class));
        assertNotNull(context.getBean(ItemService.class));
        assertNotNull(context.getBean(ItemRepository.class));
    }
}
