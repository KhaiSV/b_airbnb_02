package com.example.airbnb_clone_02.controller;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.io.IOException;

/**
 * A malformed id in the path (e.g. /homestay/abc) means the resource does not exist, so respond with 404
 * (templates/error/404.html); a query parameter of the wrong type is still a 400.
 */
@ControllerAdvice
public class NotFoundAdvice {

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public void handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletResponse response) throws IOException {
        boolean pathVariable = ex.getParameter().hasParameterAnnotation(PathVariable.class);
        response.sendError(pathVariable ? HttpServletResponse.SC_NOT_FOUND : HttpServletResponse.SC_BAD_REQUEST);
    }
}
