package com.emo.launchai;

import android.bluetooth.*;
import android.content.Context;
import android.os.SystemClock;
import java.io.*;
import java.util.UUID;
import java.util.concurrent.*;

/** One classic Bluetooth SPP connection per job; closing cancels blocked socket I/O. */
final class ElmConnection implements Closeable {
    private volatile BluetoothSocket socket;
    private volatile boolean closed;
    private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();
    void connect(Context context)throws Exception{
        String address=context.getSharedPreferences("launchai",0).getString("elm_address","");
        if(address.isEmpty())throw new IOException("Ayarlardan eşleştirilmiş ELM327 adaptörünü seç.");
        BluetoothManager manager=(BluetoothManager)context.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter=manager==null?null:manager.getAdapter();
        if(adapter==null||!adapter.isEnabled())throw new IOException("Bluetooth kapalı veya desteklenmiyor.");
        BluetoothDevice device=adapter.getRemoteDevice(address);
        if(device.getBondState()!=BluetoothDevice.BOND_BONDED)throw new IOException("Adaptörü Android Bluetooth ayarlarında eşleştir.");
        synchronized(this){if(closed)throw new IOException("İşlem iptal edildi.");socket=device.createRfcommSocketToServiceRecord(UUID.fromString("00001101-0000-1000-8000-00805F9B34FB"));}
        ScheduledFuture<?> deadline=timer.schedule(this::close,15,TimeUnit.SECONDS);
        try{socket.connect();}finally{deadline.cancel(false);}
        String reset=command("ATZ",5000);if(!reset.toUpperCase(java.util.Locale.ROOT).contains("ELM"))throw new IOException("Adaptör ELM327 olarak doğrulanamadı.");
        for(String cmd:new String[]{"ATE0","ATL0","ATS0","ATH0","ATSP0"})if(!command(cmd,3000).contains("OK"))throw new IOException("ELM327 ayarı kabul edilmedi: "+cmd);
    }
    String command(String command,int timeout)throws Exception{
        if(closed||socket==null)throw new IOException("ELM bağlantısı kapalı.");
        ScheduledFuture<?> deadline=timer.schedule(this::close,timeout,TimeUnit.MILLISECONDS);
        try{
            OutputStream out=socket.getOutputStream();out.write((command+"\r").getBytes("US-ASCII"));out.flush();
            InputStream in=socket.getInputStream();StringBuilder reply=new StringBuilder();
            while(reply.length()<16384){int b=in.read();if(b<0)throw new EOFException();if(b=='>')return reply.toString();reply.append((char)b);}
            throw new IOException("Adaptör yanıtı çok uzun.");
        }finally{deadline.cancel(false);}
    }
    String scan()throws Exception{
        String status=command("0101",18000);
        if(ObdProtocol.frames(status,0x41,1).isEmpty())throw new IOException("Motor ECU'sundan OBD yanıtı alınamadı. Kontağı ve adaptörü kontrol et.");
        String stored=command("03",8000),pending=command("07",8000),permanent=command("0A",8000);
        return "Standart motor OBD taraması; tüm araç sistemlerini kapsamaz.\n"+codes("Kayıtlı",stored,0x43)+"\n"+codes("Bekleyen",pending,0x47)+"\n"+codes("Kalıcı",permanent,0x4A)+"\nKalıcı kodlar silme komutuyla kaldırılmaz.";
    }
    private String codes(String label,String raw,int service){
        if(ObdProtocol.frames(raw,service,-1).isEmpty())return label+": ECU yanıt vermedi veya desteklemiyor; temiz olduğu doğrulanmadı.";
        java.util.List<String> codes=ObdProtocol.codes(raw,service);
        return label+": "+(codes.isEmpty()?"kod bildirilmedi":android.text.TextUtils.join(", ",codes));
    }
    String live()throws Exception{
        StringBuilder values=new StringBuilder("ELM327 ölçüm zamanı: "+new java.util.Date()+"\nDeğerler sırayla örneklenir, aynı ana ait değildir.\n");int count=0;
        for(String pid:ObdProtocol.PIDS){String value=ObdProtocol.value(pid,command(pid,8000));if(!value.isEmpty()){values.append(value).append('\n');count++;}}
        if(count==0)throw new IOException("Desteklenen canlı veri yanıtı alınamadı.");
        return values.toString();
    }
    String clear()throws Exception{
        // Recheck immediately before the write; missing values never count as zero.
        if(!ObdProtocol.stopped(command("010D",8000))||!ObdProtocol.engineOff(command("010C",8000)))throw new IOException("Silme için kontak açık, motor kapalı ve araç duruyor olmalı; hız ve devir sıfır olarak okunmalı.");
        String response=command("04",10000);
        if(ObdProtocol.frames(response,0x44,-1).isEmpty())throw new IOException("Silme onayı ECU'dan gelmedi. Sonucu doğrulamak için yeniden tara; işlemi otomatik tekrarlamıyorum.");
        return "ECU silme isteğini kabul etti. Arızanın giderildiği anlamına gelmez; readiness monitörleri sıfırlanmış olabilir.\nSilme sonrası kontrol:\n"+scan();
    }
    @Override public synchronized void close(){closed=true;BluetoothSocket s=socket;socket=null;if(s!=null)try{s.close();}catch(IOException ignored){}timer.shutdownNow();}
}
