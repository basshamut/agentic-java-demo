package com.demo.agentic.controller;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * Interfaz interactiva de Scalar API Reference conectada al esquema OpenAPI (/v3/api-docs).
 */
@Hidden
@Controller
public class ScalarUiController {

    private static final String SCALAR_HTML = """
            <!doctype html>
            <html lang="es">
              <head>
                <meta charset="utf-8" />
                <meta name="viewport" content="width=device-width, initial-scale=1" />
                <title>Agentic Java Demo · Scalar API Reference</title>
              </head>
              <body>
                <script
                  id="api-reference"
                  data-url="/v3/api-docs"
                  data-configuration='{"theme":"purple","layout":"modern","darkMode":true,"defaultHttpClient":{"targetKey":"shell","clientKey":"curl"}}'>
                </script>
                <script src="https://cdn.jsdelivr.net/npm/@scalar/api-reference"></script>
              </body>
            </html>
            """;

    @GetMapping("/")
    public String redirectToScalar() {
        return "redirect:/scalar";
    }

    @GetMapping("/bootcamp")
    public String bootcampPortal() {
        return "forward:/bootcamp/index.html";
    }

    @GetMapping(value = "/scalar", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String scalarUi() {
        return SCALAR_HTML;
    }
}
