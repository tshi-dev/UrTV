package sa.urtv.home;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.interfaces.ECPublicKey;
import java.security.spec.*;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import javax.crypto.*;
import javax.crypto.spec.*;

/** Linked phones v2. Only the ephemeral public point goes into the QR. */
final class LinkCrypto {
    private static final SecureRandom RANDOM = new SecureRandom();
    static byte[] random(int n) { byte[] b = new byte[n]; RANDOM.nextBytes(b); return b; }
    static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte v : b) s.append(Integer.toHexString(256 + (v & 255)).substring(1));
        return s.toString();
    }
    private final KeyPair pair;
    private final byte[] raw = new byte[65];

    LinkCrypto() throws GeneralSecurityException {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        pair = g.generateKeyPair();
        ECPoint p = ((ECPublicKey) pair.getPublic()).getW();
        raw[0] = 4;
        coordinate(p.getAffineX(), 33);
        coordinate(p.getAffineY(), 65);
    }
    private void coordinate(BigInteger x, int end) {
        byte[] a = x.toByteArray();
        int n = Math.min(32, a.length);
        System.arraycopy(a, a.length - n, raw, end - n, n);
    }
    String offer(String room) {
        return "https://urtv.tv/tv#" + room + "." + Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    }

    static final class Keys {
        final byte[] in, out;
        final String code;
        Keys(byte[] in, byte[] out, String code) { this.in = in; this.out = out; this.code = code; }
    }

    Keys derive(String room, byte[] id, byte[] pub) throws GeneralSecurityException {
        MessageDigest h = MessageDigest.getInstance("SHA-256");
        if (pub[0] != 4 || !MessageDigest.isEqual(id, Arrays.copyOf(h.digest(pub), 16))) throw new InvalidKeyException();
        ECPoint p = new ECPoint(new BigInteger(1, Arrays.copyOfRange(pub, 1, 33)), new BigInteger(1, Arrays.copyOfRange(pub, 33, 65)));
        ECPublicKeySpec spec = new ECPublicKeySpec(p, ((ECPublicKey) pair.getPublic()).getParams());
        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(pair.getPrivate());
        agreement.doPhase(KeyFactory.getInstance("EC").generatePublic(spec), true);
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(room.getBytes(StandardCharsets.US_ASCII), "HmacSHA256"));
        mac.init(new SecretKeySpec(mac.doFinal(agreement.generateSecret()), "HmacSHA256"));
        h.update(raw);
        long digits = ByteBuffer.wrap(h.digest(pub)).getInt() & 0xffffffffL;
        return new Keys(mac.doFinal("urtv2 p\001".getBytes(StandardCharsets.US_ASCII)),
                mac.doFinal("urtv2 t\001".getBytes(StandardCharsets.US_ASCII)), String.format(Locale.ROOT, "%06d", digits % 1000000));
    }

    static String open(byte[] packet, byte[] key) throws GeneralSecurityException {
        int i = packet[0] == 2 ? 82 : 17;
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, packet, i, 12));
        c.updateAAD(packet, 0, 17);
        return new String(c.doFinal(packet, i + 12, packet.length - i - 12), StandardCharsets.UTF_8);
    }
    static byte[] seal(byte[] id, byte[] key, String answer) throws GeneralSecurityException {
        byte[] iv = random(12);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        byte[] header = ByteBuffer.allocate(29).put((byte) 0).put(id).put(iv).array();
        c.updateAAD(header, 0, 17);
        byte[] body = c.doFinal(answer.getBytes(StandardCharsets.UTF_8));
        return ByteBuffer.allocate(29 + body.length).put(header).put(body).array();
    }
}
