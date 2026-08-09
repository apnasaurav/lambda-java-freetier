package com.apnasaurav.lambda.controller;

import com.apnasaurav.lambda.dto.InfoResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Root endpoint that documents how to call the API. */
@RestController
public class InfoController {

    private static final String USAGE = "POST /items (JSON body) to create, "
            + "GET /items/{id} to read, PUT /items/{id} to update, "
            + "DELETE /items/{id} to delete, GET /items to list";

    @RequestMapping("/")
    public InfoResponse info(HttpServletRequest request) {
        return new InfoResponse("Items API", USAGE, request.getMethod());
    }
}
