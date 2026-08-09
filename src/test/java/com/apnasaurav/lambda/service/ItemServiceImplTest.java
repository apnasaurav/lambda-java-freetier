package com.apnasaurav.lambda.service;

import com.apnasaurav.lambda.dto.ItemListResponse;
import com.apnasaurav.lambda.dto.ItemResponse;
import com.apnasaurav.lambda.exception.InvalidPayloadException;
import com.apnasaurav.lambda.exception.ItemNotFoundException;
import com.apnasaurav.lambda.model.Item;
import com.apnasaurav.lambda.repository.ItemRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Business-logic tests. The repository is mocked and the clock/id generator are
 * fixed, so assertions are fully deterministic.
 */
@ExtendWith(MockitoExtension.class)
class ItemServiceImplTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String FIXED_NOW = "2026-01-01T00:00:00Z";

    @Mock
    private ItemRepository itemRepository;

    private ItemServiceImpl itemService;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse(FIXED_NOW), ZoneOffset.UTC);
        itemService = new ItemServiceImpl(itemRepository, () -> "fixed-id", fixedClock);
    }

    private static JsonNode json(String raw) throws Exception {
        return MAPPER.readTree(raw);
    }

    @Test
    void create_generatesIdAndTimestamp() throws Exception {
        ItemResponse response = itemService.create(json("{\"role\":\"admin\"}"));

        assertEquals("fixed-id", response.getId());
        assertEquals(FIXED_NOW, response.getCreatedAt());
        assertNull(response.getUpdatedAt());

        ArgumentCaptor<Item> captor = ArgumentCaptor.forClass(Item.class);
        verify(itemRepository).save(captor.capture());
        assertEquals("admin", captor.getValue().getPayload().get("role").asText());
    }

    @Test
    void create_withNullPayload_throwsInvalidPayload() {
        assertThrows(InvalidPayloadException.class, () -> itemService.create(null));
        verify(itemRepository, never()).save(any());
    }

    @Test
    void findById_whenPresent_returnsItem() throws Exception {
        when(itemRepository.findById("id-1")).thenReturn(
                Optional.of(new Item("id-1", json("{\"role\":\"admin\"}"), FIXED_NOW, null)));

        ItemResponse response = itemService.findById("id-1");

        assertEquals("id-1", response.getId());
        assertEquals("admin", response.getPayload().get("role").asText());
    }

    @Test
    void findById_whenMissing_throwsNotFound() {
        when(itemRepository.findById("nope")).thenReturn(Optional.empty());
        assertThrows(ItemNotFoundException.class, () -> itemService.findById("nope"));
    }

    @Test
    void findAll_mapsItemsAndCount() throws Exception {
        when(itemRepository.findAll(ItemServiceImpl.LIST_LIMIT)).thenReturn(List.of(
                new Item("a", json("{\"n\":1}"), FIXED_NOW, null),
                new Item("b", json("{\"n\":2}"), FIXED_NOW, null)));

        ItemListResponse response = itemService.findAll();

        assertEquals(2, response.getCount());
        assertEquals(2, response.getItems().size());
    }

    @Test
    void update_whenPresent_setsUpdatedAt() throws Exception {
        when(itemRepository.update(any(Item.class))).thenReturn(true);

        ItemResponse response = itemService.update("id-1", json("{\"role\":\"editor\"}"));

        assertEquals("id-1", response.getId());
        assertEquals(FIXED_NOW, response.getUpdatedAt());
        assertNull(response.getCreatedAt());
    }

    @Test
    void update_whenMissing_throwsNotFound() throws Exception {
        when(itemRepository.update(any(Item.class))).thenReturn(false);
        JsonNode payload = json("{\"role\":\"editor\"}");

        assertThrows(ItemNotFoundException.class, () -> itemService.update("nope", payload));
    }

    @Test
    void delete_whenPresent_returnsId() {
        when(itemRepository.deleteById("id-1")).thenReturn(true);
        assertEquals("id-1", itemService.delete("id-1"));
    }

    @Test
    void delete_whenMissing_throwsNotFound() {
        when(itemRepository.deleteById("nope")).thenReturn(false);
        assertThrows(ItemNotFoundException.class, () -> itemService.delete("nope"));
    }
}
