package net.mcreator.theobserver.client;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** Charge the local allowance before transmission. A timeout can still incur a provider charge. */
final class RelayBudget {
    static synchronized boolean reserve(Path dir,int cents,int cap) throws IOException {
        Files.createDirectories(dir);
        Path ledger=dir.resolve("allowance.tsv");
        try(var channel=FileChannel.open(dir.resolve("allowance.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS);
            var lock=channel.tryLock()){
            if(lock==null)return false;
            String date=LocalDate.now(ZoneOffset.UTC).toString();
            int count=0,total=0;
            if(Files.exists(ledger,LinkOption.NOFOLLOW_LINKS)){
                if(Files.isSymbolicLink(ledger)||Files.size(ledger)>128)return false;
                var fields=Files.readString(ledger).strip().split("\\t");
                if(fields.length!=3 || fields[0].compareTo(date)>0)return false;
                if(fields[0].equals(date)){
                    count=Integer.parseInt(fields[1]);total=Integer.parseInt(fields[2]);
                    if(count<0||count>=24||total<0||total>cap)return false;
                }
            }
            if(total+cents>cap)return false;
            Path temp=Files.createTempFile(dir,"allowance-",".tmp");
            try{
                Files.writeString(temp,date+"\t"+(count+1)+"\t"+(total+cents));
                Files.move(temp,ledger,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }finally{Files.deleteIfExists(temp);}
            return true;
        }
    }
}
