package com.example.webcarniceria;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class GenerarHash {
    public static void main(String[] args) {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);
        String contrasena = "" ;
        String hash = encoder.encode(contrasena);
        System.out.println("HASH GENERADO:");
        System.out.println(hash);
    }
}