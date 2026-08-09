package com.apnasaurav.lambda.controller;

import com.apnasaurav.lambda.dto.DeleteResponse;
import com.apnasaurav.lambda.dto.ItemListResponse;
import com.apnasaurav.lambda.dto.ItemResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.apnasaurav.lambda.service.ItemService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST endpoints for the items resource.
 *
 * <p>Kept deliberately thin: request mapping and status codes live here, while
 * business rules live in {@link ItemService} and persistence in the repository
 * layer. Error responses are produced by the global exception handler.</p>
 */
@RestController
@RequestMapping("/items")
public class ItemController {

    private final ItemService itemService;

    public ItemController(ItemService itemService) {
        this.itemService = itemService;
    }

    /** Creates an item from an arbitrary JSON body. */
    @PostMapping
    public ResponseEntity<ItemResponse> create(@RequestBody JsonNode payload) {
        return ResponseEntity.status(HttpStatus.CREATED).body(itemService.create(payload));
    }

    /** Returns a single item, or 404 when the id is unknown. */
    @GetMapping("/{id}")
    public ItemResponse findById(@PathVariable("id") String id) {
        return itemService.findById(id);
    }

    /** Returns a page of items. */
    @GetMapping
    public ItemListResponse findAll() {
        return itemService.findAll();
    }

    /** Replaces an existing item's payload, or 404 when the id is unknown. */
    @PutMapping("/{id}")
    public ItemResponse update(@PathVariable("id") String id, @RequestBody JsonNode payload) {
        return itemService.update(id, payload);
    }

    /** Deletes an item, or 404 when the id is unknown. */
    @DeleteMapping("/{id}")
    public DeleteResponse delete(@PathVariable("id") String id) {
        return new DeleteResponse(itemService.delete(id));
    }
}
