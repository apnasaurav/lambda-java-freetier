package com.apnasaurav.lambda.controller;

import com.apnasaurav.lambda.dto.ItemListResponse;
import com.apnasaurav.lambda.dto.ItemResponse;
import com.apnasaurav.lambda.exception.ItemNotFoundException;
import com.apnasaurav.lambda.service.ItemService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web-layer tests: routing, status codes and JSON shape.
 * The service is mocked, so no AWS calls happen.
 */
@WebMvcTest(controllers = {ItemController.class, InfoController.class})
class ItemControllerTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ItemService itemService;

    private static JsonNode json(String raw) throws Exception {
        return MAPPER.readTree(raw);
    }

    @Test
    void info_returns200WithUsage() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Items API"))
                .andExpect(jsonPath("$.method").value("GET"));
    }

    @Test
    void create_returns201WithCreatedAt() throws Exception {
        when(itemService.create(any())).thenReturn(
                new ItemResponse("id-1", json("{\"role\":\"admin\"}"), "2026-01-01T00:00:00Z", null));

        mockMvc.perform(post("/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"admin\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("id-1"))
                .andExpect(jsonPath("$.payload.role").value("admin"))
                .andExpect(jsonPath("$.createdAt").value("2026-01-01T00:00:00Z"))
                .andExpect(jsonPath("$.updatedAt").doesNotExist());
    }

    @Test
    void create_withMalformedJson_returns400() throws Exception {
        mockMvc.perform(post("/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("not-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Request body must be valid JSON"));
    }

    @Test
    void findById_returns200() throws Exception {
        when(itemService.findById("id-1")).thenReturn(
                new ItemResponse("id-1", json("{\"role\":\"admin\"}"), "2026-01-01T00:00:00Z", null));

        mockMvc.perform(get("/items/id-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payload.role").value("admin"));
    }

    @Test
    void findById_whenMissing_returns404() throws Exception {
        when(itemService.findById("nope")).thenThrow(new ItemNotFoundException("nope"));

        mockMvc.perform(get("/items/nope"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("No item found with id: nope"));
    }

    @Test
    void findAll_returnsCountAndItems() throws Exception {
        when(itemService.findAll()).thenReturn(new ItemListResponse(List.of(
                new ItemResponse("a", json("{\"n\":1}"), "2026-01-01T00:00:00Z", null),
                new ItemResponse("b", json("{\"n\":2}"), "2026-01-01T00:00:00Z", null))));

        mockMvc.perform(get("/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2))
                .andExpect(jsonPath("$.items.length()").value(2));
    }

    @Test
    void update_returns200WithUpdatedAt() throws Exception {
        when(itemService.update(eq("id-1"), any())).thenReturn(
                new ItemResponse("id-1", json("{\"role\":\"editor\"}"), null, "2026-01-02T00:00:00Z"));

        mockMvc.perform(put("/items/id-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"editor\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payload.role").value("editor"))
                .andExpect(jsonPath("$.updatedAt").value("2026-01-02T00:00:00Z"));
    }

    @Test
    void update_whenMissing_returns404() throws Exception {
        when(itemService.update(eq("nope"), any())).thenThrow(new ItemNotFoundException("nope"));

        mockMvc.perform(put("/items/nope")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"editor\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_returns200WithDeletedId() throws Exception {
        when(itemService.delete("id-1")).thenReturn("id-1");

        mockMvc.perform(delete("/items/id-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deleted").value("id-1"));
    }

    @Test
    void delete_whenMissing_returns404() throws Exception {
        when(itemService.delete("nope")).thenThrow(new ItemNotFoundException("nope"));

        mockMvc.perform(delete("/items/nope"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unsupportedMethodOnCollection_returns405() throws Exception {
        mockMvc.perform(delete("/items"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error").exists());
    }
}
