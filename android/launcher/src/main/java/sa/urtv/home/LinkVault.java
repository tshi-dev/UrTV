package sa.urtv.home;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.io.*;
import java.security.KeyStore;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** Only ciphertext goes to preferences. Android owns the wrapping key, outside app backups. */
final class LinkVault {
    private static final String ALIAS = "urtv.link.v2";
    private final SharedPreferences prefs;
    private final SecretKey key;
    final String room, owner;
    final List<LinkedPhones.Phone> saved = new ArrayList<>();

    LinkVault(SharedPreferences prefs) throws Exception {
        this.prefs = prefs;
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        String box = prefs.getString("box", null);
        if (ks.containsAlias(ALIAS)) key = (SecretKey) ks.getKey(ALIAS, null);
        else {
            KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            g.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            key = g.generateKey();
            box = null;   // a new key opens nothing that was closed before it
        }
        byte[] plain = null;
        if (box != null) try {
            byte[] b = Base64.getDecoder().decode(box);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, b, 0, 12));
            plain = c.doFinal(b, 12, b.length - 12);
        } catch (AEADBadTagException | IllegalArgumentException e) { /* this box can never be opened: a new room, phones are linked again. Any other fault may pass, and is thrown */ }
        if (plain == null) {
            room = LinkCrypto.hex(LinkCrypto.random(16));
            owner = LinkCrypto.hex(LinkCrypto.random(32));
            if (!save(saved)) throw new IOException();
            return;
        }
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(plain));
        room = in.readUTF(); owner = in.readUTF();
        while (in.available() > 0) {
            String id = in.readUTF(), name = in.readUTF();
            byte[] recv = new byte[32], send = new byte[32];
            in.readFully(recv); in.readFully(send);
            LinkedPhones.Phone p = new LinkedPhones.Phone(id, new LinkCrypto.Keys(recv, send, null), name);
            p.parent = in.readBoolean(); p.away = in.readBoolean(); p.wish = in.readLong(); p.grant = in.readUTF();
            saved.add(p);
        }
    }

    boolean save(Collection<LinkedPhones.Phone> phones) {
        try {
            ByteArrayOutputStream plain = new ByteArrayOutputStream(), box = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(plain);
            out.writeUTF(room); out.writeUTF(owner);
            for (LinkedPhones.Phone p : phones) {
                out.writeUTF(p.id); out.writeUTF(p.name);
                out.write(p.keys.in); out.write(p.keys.out);
                out.writeBoolean(p.parent); out.writeBoolean(p.away); out.writeLong(p.wish); out.writeUTF(p.grant);
            }
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key);
            box.write(c.getIV()); box.write(c.doFinal(plain.toByteArray()));
            return prefs.edit().putString("box", Base64.getEncoder().encodeToString(box.toByteArray())).commit();
        } catch (Exception e) { return false; }
    }
}
