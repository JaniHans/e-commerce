package com.example.kmdb.exceptions;

import backend.exception.DuplicateException;
import backend.exception.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(DuplicateException.class)
    @ResponseStatus(value= HttpStatus.CONFLICT)
    @ResponseBody
    public ErrorResponse requestHandlingNoHandlerFound(DuplicateException ex) {
        return new ErrorResponse(ex.getMessage(), 409) ;

    }

}
