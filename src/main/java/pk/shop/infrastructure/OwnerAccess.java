package pk.shop.infrastructure;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.*;
import java.util.Base64;

public final class OwnerAccess {
    private OwnerAccess(){ }
    public static String hash(String pin)throws Exception{
        if(pin==null||!pin.matches("[0-9]{6,12}"))throw new IllegalArgumentException("Use an owner PIN of 6 to 12 digits.");
        byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);return Base64.getEncoder().encodeToString(salt)+":"+Base64.getEncoder().encodeToString(derive(pin,salt));
    }
    public static boolean verify(String pin,String stored)throws Exception{String[] parts=stored.split(":");if(parts.length!=2)return false;return MessageDigest.isEqual(derive(pin,Base64.getDecoder().decode(parts[0])),Base64.getDecoder().decode(parts[1]));}
    private static byte[] derive(String pin,byte[] salt)throws Exception{PBEKeySpec spec=new PBEKeySpec(pin.toCharArray(),salt,210000,256);try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}finally{spec.clearPassword();}}
}
