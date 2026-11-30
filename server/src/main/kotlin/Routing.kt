package com.example

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Application.configureRouting() {
    routing {
        get("/") {
            call.respondText("Welcome to CS4530 Server!")
        }

        get("/product/{number1}/{number2}") {
            val number1 = call.parameters["number1"]?.toDoubleOrNull()
            val number2 = call.parameters["number2"]?.toDoubleOrNull()

            if (number1==null || number2==null) {
                call.respondText ("Invalid numbers", status = HttpStatusCode.BadRequest)
                return@get
            }

            call.respondText { "The product is: ${number1*number2}" }
        }
        

        get("/json/kotlinx-serialization") {
            call.respond(mapOf("hello" to "world"))
        }
    }
}