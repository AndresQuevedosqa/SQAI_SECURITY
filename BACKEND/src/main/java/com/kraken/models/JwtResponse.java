package com.kraken.models;
//Modelo que brinda el JWT para que responda a la solicitud
public class JwtResponse {
    private String token;

    public JwtResponse(String token) {
        this.token = token;
    }

    public String getToken() {
        return token;
    }
}