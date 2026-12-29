package app.carhome.launcher;

import static org.junit.Assert.*;
import java.io.*;
import java.util.*;
import org.junit.Test;

public class ElmTest {
    /** A pretend plug. Answers like a real one: echo at first, "SEARCHING...", spaces, stray zeros and a ">" at the end. */
    static final class Plug {
        final Map<String, String> says = new HashMap<>();
        final List<String> asked = Collections.synchronizedList(new ArrayList<>());
        private final Deque<Integer> waiting = new ArrayDeque<>();
        private final StringBuilder line = new StringBuilder();
        private boolean echo = true;

        Plug() {
            put("ATZ", "\r\rELM327 v1.5", "ATE0", "OK", "ATL0", "OK", "ATS0", "OK", "ATH0", "OK", "ATSP0", "OK", "ATRV", "12.6V", "ATDPN", "A6",
                "0100", "SEARCHING...\r41 00 98 3A 80 13", "0120", "4120A0000001", "0140", "414040008000", "010C", "410C0FA0", "0105", "41057B", "0104", "410480",
                "010D", "410D32", "0142", "41423714", "010B", "410B23", "010F", "410F3C", "0151", "415101", "03", "4300", "07", "4700");
        }

        void put(String... s) { for (int i = 0; i < s.length; i += 2) says.put(s[i], s[i + 1]); }

        final InputStream in = new InputStream() {
            @Override public int available() { synchronized (waiting) { return waiting.size(); } }
            @Override public int read() { synchronized (waiting) { return waiting.isEmpty() ? -1 : waiting.poll(); } }
        };
        final OutputStream out = new OutputStream() {
            @Override public void write(int c) {
                if (c != '\r') { line.append((char) c); return; }
                String q = line.toString();
                line.setLength(0);
                asked.add(q);
                String a = (echo ? q + "\r" : "") + says.getOrDefault(q, "NO DATA") + "\r\r>";
                if (q.equals("ATE0")) echo = false;
                synchronized (waiting) { waiting.add(0); for (char x : a.toCharArray()) waiting.add((int) x); }
            }
        };
    }

    static Elm meet(Plug p) throws IOException { Elm e = new Elm(p.in, p.out); e.start(); assertTrue(e.car()); return e; }

    @Test public void readsACar() throws IOException {
        Plug p = new Plug();
        Elm e = meet(p);
        assertTrue(e.needsSize);
        assertTrue(e.values(0));
        assertEquals(1000, e.rpm, 0); assertEquals(83, e.temp, 0); assertEquals(50, e.load, .5); assertEquals(50, e.kmh, 0); assertEquals(14.1, e.volts, .01);
        assertTrue("No size, no guess", Double.isNaN(e.fuel));
        assertTrue(e.values(1.0));
        assertEquals(.912, e.fuel, .001); // 2.774 g of air a second, worked out by hand.
        e.readCodes();
        assertTrue(e.codes.isEmpty());
    }

    @Test public void onlyEverAsks() throws IOException {
        Plug p = new Plug();
        Elm e = meet(p);
        e.values(1);
        e.readCodes();
        for (String q : p.asked) assertTrue(q, q.matches("AT(Z|E0|L0|S0|H0|SP0|RV|DPN)|01[0-9A-F]{2}|03|07"));
    }

    @Test public void asksOnlyForWhatTheCarHas() throws IOException {
        Plug p = new Plug();
        meet(p).values(1);
        assertFalse(p.asked.contains("0110"));
        assertFalse(p.asked.contains("015E"));
    }

    @Test public void prefersTheCarsOwnFuelFigure() throws IOException {
        Plug p = new Plug();
        p.put("0140", "414040008004", "015E", "415E0028");
        Elm e = meet(p);
        assertFalse(e.needsSize);
        e.values(1);
        assertEquals(2, e.fuel, 0);
        p = new Plug();
        p.put("0100", "4100983B8013", "0110", "41100190"); // 4 g of air a second.
        e = meet(p);
        e.values(0);
        assertEquals(1.31, e.fuel, .01);
    }

    @Test public void noFuelSumForDiesel() throws IOException {
        Plug p = new Plug();
        p.put("0100", "4100983B8013", "0110", "41100190", "0151", "415104");
        Elm e = meet(p);
        e.values(1.5);
        assertTrue(Double.isNaN(e.fuel));
    }

    @Test public void ignitionOff() throws IOException {
        Plug p = new Plug();
        Elm e = meet(p);
        p.put("010C", "NO DATA", "0105", "UNABLE TO CONNECT");
        assertTrue(e.values(0)); assertTrue(e.values(0)); assertFalse(e.values(0));
        p.put("0100", "UNABLE TO CONNECT");
        assertFalse(e.car());
        assertEquals(12.6, e.volts, 0);
        assertTrue(Double.isNaN(e.temp));
    }

    @Test public void refusesOtherDevices() throws IOException {
        Plug p = new Plug();
        p.put("ATE0", "?");
        try { new Elm(p.in, p.out).start(); fail(); } catch (IOException e) { /* As it should be. */ }
    }

    @Test public void faultCodes() {
        assertEquals(Arrays.asList("P0301", "P0133"), Elm.codes("430203010133", "43", true));
        assertEquals("Filled up to eight bytes", Arrays.asList("P0301"), Elm.codes("43010301AAAAAAAA", "43", true));
        assertEquals("Two computers", Arrays.asList("P0301", "U0100"), Elm.codes("43010301\r4301C100\r", "43", true));
        assertEquals("Split over lines", Arrays.asList("P0101", "P0102", "C0103", "B0104"), Elm.codes("00A\r0:430401010102\r1:41038104000000\r", "43", true));
        assertNull("Can't be told apart", Elm.codes("00A\r00A\r0:430401010102\r0:430401010102\r1:41038104000000\r", "43", true));
        assertNull("Cut short", Elm.codes("00A\r0:430401010102\r", "43", true));
        assertEquals("Older car", Arrays.asList("P0133"), Elm.codes("43013300000000", "43", false));
        assertTrue(Elm.codes("43000000000000", "43", false).isEmpty());
        assertTrue(Elm.codes("NODATA\r", "43", false).isEmpty());
        assertNull(Elm.codes("NODATA\r", "43", true));
        assertNull(Elm.codes("CANERROR\r", "43", true));
    }

    @Test public void waitingCodesAreMarked() throws IOException {
        Plug p = new Plug();
        p.put("03", "43010301", "07", "470203010420");
        Elm e = meet(p);
        e.readCodes();
        assertEquals(Arrays.asList("P0301", "P0420?"), e.codes);
    }

    @Test public void rubbishIsIgnored() {
        assertNull(Elm.bytes("410C", 0x0C, 2));
        assertNull(Elm.bytes("7F010C12\rSTOPPED", 0x0C, 2));
        assertNull(Elm.bytes("410CZZZZ", 0x0C, 2));
        assertEquals(0, Elm.mask("?", 0));
        assertTrue(Double.isNaN(Elm.volts("?")));
    }

    @Test public void warnings() {
        Elm e = new Elm(null, null);
        Elm.Watch w = new Elm.Watch();
        assertNull(w.check(0, e));
        e.volts = 9.5; e.rpm = 200;
        assertNull("Starting", w.check(1000, e));
        e.volts = 14.1; e.rpm = 900;
        assertNull(w.check(3000, e));
        e.volts = 12;
        assertNull(w.check(10000, e));
        assertEquals("Battery not charging", w.check(70000, e));
        e.volts = 11.2; e.rpm = 0;
        assertEquals("Battery is low", w.check(80000, e));
        e.temp = 111;
        assertEquals("Battery is low", w.check(81000, e));
        e.temp = 113;
        assertEquals("Engine too hot", w.check(82000, e));
        e.temp = 107;
        assertEquals("Doesn't flicker", "Engine too hot", w.check(83000, e));
        e.temp = 100; e.volts = 13;
        assertNull(w.check(84000, e));
    }

    @Test public void meanings() {
        assertEquals("Ignition or misfire", Elm.about("P0301"));
        assertEquals("Exhaust and emissions", Elm.about("P0420?"));
        assertEquals("Fuel and air supply", Elm.about("P0171"));
        assertEquals("Gearbox", Elm.about("P0741"));
        assertEquals("Set by the car's maker. Ask a workshop", Elm.about("P1351"));
        assertEquals("Wiring between the car's computers", Elm.about("U0100"));
    }

    @Test public void explainsFaults() {
        Set<String> seen = new HashSet<>();
        for (String c : Faults.codes()) {
            assertTrue(c, c.matches("[PCBU][0-3][0-9A-F]{3}")); assertTrue("Twice: " + c, seen.add(c));
            Faults.Fault f = Faults.of(c);
            assertTrue(c, f.known && f.causes.endsWith(".") && !f.drive.startsWith("If the car drives normally"));
        }
        assertEquals("Cylinder 3 misfires", Faults.of("P0303").title); assertEquals("Cylinder 12 misfires", Faults.of("P0312?").title);
        assertTrue(Faults.of("P0301").serious); assertFalse(Faults.of("P0420").serious);
        assertTrue(Faults.of("P0217").drive.startsWith("No.")); assertTrue(Faults.of("P0524").drive.startsWith("No."));
        assertFalse(Faults.of("P0313").known); assertFalse(Faults.of("P1351").known); assertEquals("A code of the car's maker", Faults.of("P1351").title);
        assertTrue("Unknown brake code", Faults.of("C1234").drive.contains("braking")); assertTrue("Unknown airbag code", Faults.of("B1234").drive.contains("airbags"));
    }
}
