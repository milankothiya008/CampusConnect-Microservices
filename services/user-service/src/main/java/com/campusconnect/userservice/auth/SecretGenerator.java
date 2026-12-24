package com.campusconnect.userservice.auth;
import javax.crypto.KeyGenerator;
import java.util.Base64;

public class SecretGenerator {

    public static void main(String[] args) throws Exception {
        KeyGenerator keyGenerator = KeyGenerator.getInstance("HmacSHA256");
        keyGenerator.init(256);
        byte[] key = keyGenerator.generateKey().getEncoded();
        System.out.println(Base64.getEncoder().encodeToString(key));
    }
}
