package pk.shop.infrastructure;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

/** Windows DPAPI CurrentUser protection; secrets are excluded from database backups. */
public final class Credentials {
    private final Path folder;
    public Credentials(Path folder){this.folder=folder.resolve("credentials");}
    public void save(String name,String value)throws Exception{if(value==null||value.isBlank())return;Files.createDirectories(folder);String protectedValue=convert(value,true);Files.writeString(folder.resolve(name+".key"),protectedValue,StandardCharsets.UTF_8);}
    public String read(String name)throws Exception{Path file=folder.resolve(name+".key");return Files.exists(file)?convert(Files.readString(file),false):"";}
    public boolean has(String name){return Files.isRegularFile(folder.resolve(name+".key"));}
    private String convert(String input,boolean protect)throws Exception{
        String command="Add-Type -AssemblyName System.Security; $v=[Console]::In.ReadToEnd(); "+(protect?"$b=[Convert]::FromBase64String($v); $r=[Security.Cryptography.ProtectedData]::Protect($b,$null,[Security.Cryptography.DataProtectionScope]::CurrentUser); [Console]::Write([Convert]::ToBase64String($r))":"$b=[Convert]::FromBase64String($v); $r=[Security.Cryptography.ProtectedData]::Unprotect($b,$null,[Security.Cryptography.DataProtectionScope]::CurrentUser); [Console]::Write([Text.Encoding]::UTF8.GetString($r))");
        Process process=new ProcessBuilder("powershell.exe","-NoProfile","-NonInteractive","-WindowStyle","Hidden","-Command",command).start();
        try(var out=process.getOutputStream()){out.write((protect?Base64.getEncoder().encodeToString(input.getBytes(StandardCharsets.UTF_8)):input).getBytes(StandardCharsets.UTF_8));}
        if(!process.waitFor(15,TimeUnit.SECONDS)){process.destroyForcibly();throw new IllegalStateException("Credential protection timed out. Try again.");}if(process.exitValue()!=0)throw new IllegalStateException("Windows could not access the protected API credential.");return new String(process.getInputStream().readAllBytes(),StandardCharsets.UTF_8).strip();
    }
}
