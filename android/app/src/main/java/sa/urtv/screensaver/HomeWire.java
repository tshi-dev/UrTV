package sa.urtv.screensaver;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** One round, fresh device keys. A friend's invitation also authenticates the exchange.
 * Only fixed-size numbers cross the link. No input is ever displayed as text. */
final class HomeWire {
    private final KeyPair own;
    private final byte[] invitation;
    private SecretKeySpec incoming, outgoing;
    private int sent, received;

    HomeWire(byte[] invite) throws GeneralSecurityException {
        invitation = invite;
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        own = g.generateKeyPair();
    }

    static byte[] invite() {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        return bytes;
    }

    static byte[] parse(String key) {
        if (key == null || !key.matches("[A-Za-z0-9_-]{21}[AQgw]")) return null;
        byte[] raw = new byte[16];
        int bits = 0, n = 0, at = 0;
        for (int i = 0; i < key.length(); i++) {
            bits = (bits << 6) | "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_".indexOf(key.charAt(i));
            n += 6;
            if (n >= 8) { n -= 8; raw[at++] = (byte) (bits >> n); }
        }
        return raw;
    }

    byte[] hello() { return own.getPublic().getEncoded(); }

    long agree(byte[] peer, boolean first) throws GeneralSecurityException {
        if (peer.length != 91 || outgoing != null) throw new GeneralSecurityException();
        KeyAgreement ka = KeyAgreement.getInstance("ECDH");
        ka.init(own.getPrivate());
        ka.doPhase(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(peer)), true);
        byte[] shared = ka.generateSecret();
        byte[] secret = ByteBuffer.allocate(shared.length + invitation.length).put(shared).put(invitation).array();
        SecretKeySpec a = new SecretKeySpec(RelayLink.part("homes1 first", secret), "AES");
        SecretKeySpec b = new SecretKeySpec(RelayLink.part("homes1 second", secret), "AES");
        outgoing = first ? a : b;
        incoming = first ? b : a;
        return ByteBuffer.wrap(RelayLink.part("homes1 quiz", secret)).getLong();
    }

    private static byte[] crypt(int mode, SecretKeySpec key, int counter, byte[] data) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(128, ByteBuffer.allocate(12).putInt(counter).array()));
        return cipher.doFinal(data);
    }

    byte[] seal(int kind, int card, int value, int ms) throws GeneralSecurityException {
        return crypt(Cipher.ENCRYPT_MODE, outgoing, ++sent,
                ByteBuffer.allocate(7).put((byte) kind).put((byte) card).put((byte) value).putInt(ms).array());
    }

    ByteBuffer open(byte[] bytes) throws GeneralSecurityException {
        if (bytes.length != 23) throw new GeneralSecurityException();
        return ByteBuffer.wrap(crypt(Cipher.DECRYPT_MODE, incoming, ++received, bytes));
    }
}
