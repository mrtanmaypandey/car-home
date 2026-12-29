package app.carhome.launcher;

import java.util.HashMap;
import java.util.Map;

/** Plain words for the standard fault codes (SAE J2012, the same in every car). Codes a maker made up can't be known here, and it says so. */
final class Faults {
    /** Code, meaning, usual causes, and how urgent: see drive(). */
    private static final String ALL =
        "P0010|Valve timing control, electrical|The timing valve, its plug or wiring|G\n" +
        "P0011|Intake valve timing too early|Low or old engine oil, or a sticking timing valve|G\n" +
        "P0012|Intake valve timing too late|Low or old engine oil, or a sticking timing valve|G\n" +
        "P0013|Exhaust valve timing control, electrical|The timing valve, its plug or wiring|G\n" +
        "P0014|Exhaust valve timing too early|Low or old engine oil, or a sticking timing valve|G\n" +
        "P0015|Exhaust valve timing too late|Low or old engine oil, or a sticking timing valve|G\n" +
        "P0016|Crankshaft and camshaft don't line up|A stretched timing chain or slipped belt, or one of their sensors|C\n" +
        "P0017|Crankshaft and exhaust camshaft don't line up|A stretched timing chain or slipped belt, or one of their sensors|C\n" +
        "P0030|Heater of the front oxygen sensor|The sensor itself, a fuse or wiring|N\n" +
        "P0031|Heater of the front oxygen sensor, low|The sensor itself, a fuse or wiring|N\n" +
        "P0032|Heater of the front oxygen sensor, high|The sensor itself or its wiring|N\n" +
        "P0036|Heater of the rear oxygen sensor|The sensor itself, a fuse or wiring|N\n" +
        "P0037|Heater of the rear oxygen sensor, low|The sensor itself, a fuse or wiring|N\n" +
        "P0038|Heater of the rear oxygen sensor, high|The sensor itself or its wiring|N\n" +
        "P0068|Air flow doesn't match the throttle|An air leak after the throttle, or a dirty air flow sensor or throttle|G\n" +
        "P0087|Fuel pressure too low|A clogged fuel filter, a weak fuel pump or a leak. Look and smell for fuel under the car|F\n" +
        "P0088|Fuel pressure too high|The pressure regulator, its sensor, or a blocked return line|G\n" +
        "P0100|Air flow sensor, electrical|The sensor, its plug or wiring|G\n" +
        "P0101|Air flow sensor reads wrong|A dirty sensor, a clogged air filter or an air leak|G\n" +
        "P0102|Air flow sensor reads too low|An unplugged or dirty sensor, or wiring|G\n" +
        "P0103|Air flow sensor reads too high|The sensor or its wiring|G\n" +
        "P0105|Intake pressure sensor, electrical|The sensor, its plug or wiring|G\n" +
        "P0106|Intake pressure sensor reads wrong|A dirty sensor, a loose hose or an air leak|G\n" +
        "P0107|Intake pressure sensor reads too low|The sensor, its plug or wiring|G\n" +
        "P0108|Intake pressure sensor reads too high|A loose hose, an air leak, the sensor or its wiring|G\n" +
        "P0110|Intake air temperature sensor|The sensor, its plug or wiring|N\n" +
        "P0111|Intake air temperature reads wrong|The sensor, its plug or wiring|N\n" +
        "P0112|Intake air temperature sensor, low signal|The sensor or its wiring|N\n" +
        "P0113|Intake air temperature sensor, high signal|Often an unplugged sensor, or its wiring|N\n" +
        "P0115|Engine temperature sensor|The sensor, its plug or wiring|T\n" +
        "P0116|Engine temperature reads wrong|The sensor, the thermostat or too little coolant|T\n" +
        "P0117|Engine temperature sensor, low signal|The sensor or its wiring|T\n" +
        "P0118|Engine temperature sensor, high signal|Often an unplugged sensor, or its wiring|T\n" +
        "P0120|Throttle or pedal sensor, electrical|The sensor, its plug or wiring, or the throttle body|P\n" +
        "P0121|Throttle or pedal sensor reads wrong|A dirty throttle body, the sensor or its wiring|P\n" +
        "P0122|Throttle or pedal sensor reads too low|The sensor, its plug or wiring|P\n" +
        "P0123|Throttle or pedal sensor reads too high|The sensor, its plug or wiring|P\n" +
        "P0125|Engine takes too long to warm up|Often a thermostat stuck open, or too little coolant|T\n" +
        "P0128|Engine stays too cool|Often a thermostat stuck open, or too little coolant|T\n" +
        "P0130|Front oxygen sensor, electrical|The sensor, its wiring or an exhaust leak|N\n" +
        "P0131|Front oxygen sensor reads too low|The sensor, its wiring or an exhaust leak|N\n" +
        "P0132|Front oxygen sensor reads too high|The sensor, its wiring or too much fuel|N\n" +
        "P0133|Front oxygen sensor is slow|An old sensor or an exhaust leak|N\n" +
        "P0134|Front oxygen sensor gives no signal|The sensor, its heater or wiring|N\n" +
        "P0135|Heater of the front oxygen sensor|The sensor itself, a fuse or wiring|N\n" +
        "P0136|Rear oxygen sensor, electrical|The sensor, its wiring or an exhaust leak|N\n" +
        "P0137|Rear oxygen sensor reads too low|The sensor, its wiring or an exhaust leak|N\n" +
        "P0138|Rear oxygen sensor reads too high|The sensor or its wiring|N\n" +
        "P0139|Rear oxygen sensor is slow|An old sensor or an exhaust leak|N\n" +
        "P0140|Rear oxygen sensor gives no signal|The sensor, its heater or wiring|N\n" +
        "P0141|Heater of the rear oxygen sensor|The sensor itself, a fuse or wiring|N\n" +
        "P0170|Fuel mixture can't be corrected|An air leak, a dirty air flow sensor or the fuel pressure|G\n" +
        "P0171|Too much air or too little fuel|An air leak, a dirty air flow sensor or low fuel pressure|G\n" +
        "P0172|Too much fuel or too little air|A clogged air filter, a leaking injector or high fuel pressure|G\n" +
        "P0174|Too much air or too little fuel, second side|An air leak, a dirty air flow sensor or low fuel pressure|G\n" +
        "P0175|Too much fuel or too little air, second side|A clogged air filter, a leaking injector or high fuel pressure|G\n" +
        "P0190|Fuel pressure sensor, electrical|The sensor, its plug or wiring|P\n" +
        "P0191|Fuel pressure sensor reads wrong|The sensor, a clogged fuel filter or the fuel pump|P\n" +
        "P0192|Fuel pressure sensor reads too low|The sensor or its wiring|P\n" +
        "P0193|Fuel pressure sensor reads too high|The sensor or its wiring|P\n" +
        "P0200|Fuel injector, electrical|An injector, its plug or wiring|M\n" +
        "P0217|The engine got too hot|Too little coolant, a leak, the radiator fan, the thermostat or the water pump|S\n" +
        "P0218|The gearbox got too hot|Heavy load, low gearbox oil or a blocked oil cooler|H\n" +
        "P0219|The engine turned too fast|Often a wrong downshift|N\n" +
        "P0220|Second throttle or pedal sensor, electrical|The sensor, its plug or wiring, or the throttle body|P\n" +
        "P0221|Second throttle or pedal sensor reads wrong|A dirty throttle body, the sensor or its wiring|P\n" +
        "P0222|Second throttle or pedal sensor reads too low|The sensor, its plug or wiring|P\n" +
        "P0223|Second throttle or pedal sensor reads too high|The sensor, its plug or wiring|P\n" +
        "P0230|Fuel pump, electrical|The pump's relay, a fuse, wiring or the pump|P\n" +
        "P0234|Turbo pressure too high|A stuck turbo control, a loose hose or a sensor|G\n" +
        "P0299|Turbo pressure too low|A split or loose turbo hose, a stuck turbo control or a worn turbo|G\n" +
        "P0300|Several cylinders misfire|Worn spark plugs, ignition coils, bad fuel or an air leak|M\n" +
        "P0325|Knock sensor, electrical|The sensor, its plug or wiring|G\n" +
        "P0326|Knock sensor reads wrong|The sensor, poor fuel or a knocking engine|G\n" +
        "P0327|Knock sensor reads too low|The sensor, its plug or wiring|G\n" +
        "P0328|Knock sensor reads too high|The sensor, its wiring or a knocking engine|G\n" +
        "P0335|Crankshaft sensor, electrical|The sensor, its plug or wiring|P\n" +
        "P0336|Crankshaft sensor reads wrong|The sensor, its toothed ring or wiring|P\n" +
        "P0340|Camshaft sensor, electrical|The sensor, its plug or wiring|P\n" +
        "P0341|Camshaft sensor reads wrong|The sensor, its wiring or the timing chain or belt|P\n" +
        "P0350|Ignition coil, electrical|A coil, its plug or wiring|M\n" +
        "P0380|Glow plugs, electrical|A glow plug, their relay or a fuse. A cold start may be hard|N\n" +
        "P0400|Exhaust gas recirculation flow|A dirty or stuck EGR valve, or its passages|N\n" +
        "P0401|Too little exhaust gas recirculated|A dirty or stuck EGR valve, or blocked passages|N\n" +
        "P0402|Too much exhaust gas recirculated|An EGR valve stuck open|G\n" +
        "P0403|EGR valve, electrical|The valve, its plug or wiring|N\n" +
        "P0404|EGR valve moves wrong|A dirty or stuck EGR valve|N\n" +
        "P0410|Extra air pump for the exhaust|The air pump, its valve, a relay or a fuse|N\n" +
        "P0411|Extra air for the exhaust flows wrong|The air pump, its valve or a hose|N\n" +
        "P0420|Catalytic converter works poorly|A worn converter, an old oxygen sensor or an exhaust leak. Fix any misfire first|N\n" +
        "P0430|Catalytic converter works poorly, second side|A worn converter, an old oxygen sensor or an exhaust leak. Fix any misfire first|N\n" +
        "P0440|Fuel vapour system|A loose or worn fuel cap, a hose or a valve|N\n" +
        "P0441|Fuel vapour flows wrong|The purge valve or a hose|N\n" +
        "P0442|Small leak of fuel vapour|A loose or worn fuel cap, or a cracked hose|N\n" +
        "P0443|Fuel vapour purge valve, electrical|The valve, its plug or wiring|N\n" +
        "P0446|Fuel vapour vent, control|The vent valve, a blocked filter or wiring|N\n" +
        "P0451|Fuel vapour pressure sensor reads wrong|The sensor or a hose|N\n" +
        "P0452|Fuel vapour pressure sensor, low|The sensor or its wiring|N\n" +
        "P0453|Fuel vapour pressure sensor, high|The sensor or its wiring|N\n" +
        "P0455|Large leak of fuel vapour|Often a missing or loose fuel cap, or a hose that came off|N\n" +
        "P0456|Very small leak of fuel vapour|A worn fuel cap or a cracked hose|N\n" +
        "P0457|Fuel vapour leak, fuel cap|Close the fuel cap until it clicks. It can take a few drives to clear|N\n" +
        "P0460|Fuel level sensor, electrical|The sensor in the tank or its wiring|L\n" +
        "P0461|Fuel level sensor reads wrong|The sensor in the tank|L\n" +
        "P0462|Fuel level sensor reads too low|The sensor in the tank or its wiring|L\n" +
        "P0463|Fuel level sensor reads too high|The sensor in the tank or its wiring|L\n" +
        "P0480|Radiator fan, electrical|The fan, its relay, a fuse or wiring|T\n" +
        "P0481|Second radiator fan, electrical|The fan, its relay, a fuse or wiring|T\n" +
        "P0500|Road speed sensor|The sensor or its wiring. The speedometer may be wrong|G\n" +
        "P0501|Road speed sensor reads wrong|The sensor or its wiring. The speedometer may be wrong|G\n" +
        "P0504|Brake light switch|The switch at the brake pedal. Check that the brake lights work|K\n" +
        "P0505|Idle speed control|A dirty throttle body, the idle valve or an air leak|G\n" +
        "P0506|Idle speed too low|A dirty throttle body, the idle valve or a clogged air filter|G\n" +
        "P0507|Idle speed too high|An air leak, a dirty throttle body or the idle valve|G\n" +
        "P0513|Key not recognised|The key's chip or the immobiliser. Try the spare key|N\n" +
        "P0520|Oil pressure sensor, electrical|The sensor or its wiring|O\n" +
        "P0521|Oil pressure reads wrong|Low or old oil, the sensor, or worn parts|O\n" +
        "P0522|Oil pressure sensor reads low|Low oil, the sensor or its wiring|O\n" +
        "P0523|Oil pressure sensor reads high|The sensor or its wiring|O\n" +
        "P0524|Oil pressure too low|Too little oil or a failing oil pump|S\n" +
        "P0530|Air conditioning pressure sensor|The sensor or its wiring. The air conditioning may not cool|N\n" +
        "P0531|Air conditioning pressure reads wrong|Too little refrigerant or the sensor|N\n" +
        "P0532|Air conditioning pressure sensor, low|Too little refrigerant, the sensor or its wiring|N\n" +
        "P0533|Air conditioning pressure sensor, high|Too much refrigerant, the sensor or its wiring|N\n" +
        "P0560|Battery voltage wrong|The battery, its clamps or the alternator|V\n" +
        "P0562|Battery voltage too low|A weak alternator, an old battery or loose clamps|V\n" +
        "P0563|Battery voltage too high|The alternator's regulator|Q\n" +
        "P0571|Brake switch|The switch at the brake pedal. Check that the brake lights work|K\n" +
        "P0600|Data link of the engine computer|Wiring, low voltage or the computer|G\n" +
        "P0601|Engine computer memory check failed|The computer or its software|G\n" +
        "P0602|Engine computer isn't programmed|Its software. A workshop has to load it|G\n" +
        "P0603|Engine computer lost its memory|Often a disconnected or empty battery. If it returns, the computer or its supply|N\n" +
        "P0604|Engine computer memory fault|The computer or its supply|G\n" +
        "P0605|Engine computer memory fault|The computer or its software|G\n" +
        "P0606|Engine computer fault|The computer or its supply|G\n" +
        "P0620|Alternator control|The alternator, its plug or wiring|V\n" +
        "P0622|Alternator field control|The alternator, its plug or wiring|V\n" +
        "P0627|Fuel pump control, electrical|The pump's relay, a fuse, wiring or the pump|P\n" +
        "P0638|Throttle doesn't follow its command|A dirty or stuck throttle body, or wiring|P\n" +
        "P0650|Engine warning light, electrical|The light or its wiring. It may not warn you|N\n" +
        "P0685|Power relay of the engine computer|The main relay, a fuse or wiring|P\n" +
        "P0700|The gearbox reported a fault|The gearbox computer keeps the real code. A workshop can read it|X\n" +
        "P0705|Gear position sensor|The sensor at the gearbox, its setting or wiring|X\n" +
        "P0706|Gear position sensor reads wrong|The sensor at the gearbox, its setting or wiring|X\n" +
        "P0710|Gearbox oil temperature sensor|The sensor or its wiring|X\n" +
        "P0711|Gearbox oil temperature reads wrong|The sensor, or low or old gearbox oil|X\n" +
        "P0715|Gearbox input speed sensor|The sensor or its wiring|X\n" +
        "P0716|Gearbox input speed reads wrong|The sensor or its wiring|X\n" +
        "P0717|Gearbox input speed, no signal|The sensor or its wiring|X\n" +
        "P0720|Gearbox output speed sensor|The sensor or its wiring|X\n" +
        "P0721|Gearbox output speed reads wrong|The sensor or its wiring|X\n" +
        "P0722|Gearbox output speed, no signal|The sensor or its wiring|X\n" +
        "P0730|Wrong gear ratio|Low or old gearbox oil, a valve or slipping parts|X\n" +
        "P0740|Torque converter clutch|A valve in the gearbox, its wiring or old gearbox oil|X\n" +
        "P0741|Torque converter clutch doesn't lock|Old gearbox oil, a valve or the converter|X\n" +
        "P0743|Torque converter clutch, electrical|A valve in the gearbox or its wiring|X\n" +
        "P0750|Gearbox shift valve A|The valve, its wiring or low or old gearbox oil|X\n" +
        "P0755|Gearbox shift valve B|The valve, its wiring or low or old gearbox oil|X\n" +
        "P0760|Gearbox shift valve C|The valve, its wiring or low or old gearbox oil|X\n" +
        "P0765|Gearbox shift valve D|The valve, its wiring or low or old gearbox oil|X\n" +
        "P0770|Gearbox shift valve E|The valve, its wiring or low or old gearbox oil|X\n" +
        "P2002|Diesel particle filter works poorly|A worn or damaged filter, or its pressure sensor|G\n" +
        "P2096|Too little fuel after the converter|An exhaust leak, an oxygen sensor or low fuel pressure|G\n" +
        "P2097|Too much fuel after the converter|An oxygen sensor, a leaking injector or high fuel pressure|G\n" +
        "P2100|Throttle motor, electrical|The throttle body, its plug or wiring|P\n" +
        "P2101|Throttle motor works wrong|A dirty or worn throttle body, or its wiring|P\n" +
        "P2111|Throttle stuck open|A dirty or worn throttle body|S\n" +
        "P2112|Throttle stuck closed|A dirty or worn throttle body|P\n" +
        "P2118|Throttle motor current|A stuck throttle body or its wiring|P\n" +
        "P2119|Throttle doesn't move as it should|A dirty or worn throttle body|P\n" +
        "P2122|Pedal sensor reads too low|The accelerator pedal's sensor, its plug or wiring|P\n" +
        "P2123|Pedal sensor reads too high|The accelerator pedal's sensor, its plug or wiring|P\n" +
        "P2127|Second pedal sensor reads too low|The accelerator pedal's sensor, its plug or wiring|P\n" +
        "P2128|Second pedal sensor reads too high|The accelerator pedal's sensor, its plug or wiring|P\n" +
        "P2135|Throttle sensors disagree|The throttle body, its plug or wiring|P\n" +
        "P2138|Pedal sensors disagree|The accelerator pedal's sensor, its plug or wiring|P\n" +
        "P2187|Too little fuel at idle|An air leak or a dirty air flow sensor|G\n" +
        "P2188|Too much fuel at idle|A leaking injector, the purge valve or high fuel pressure|G\n" +
        "P2195|Front oxygen sensor stuck on too little fuel|An air or exhaust leak, or the sensor|G\n" +
        "P2196|Front oxygen sensor stuck on too much fuel|A leaking injector, high fuel pressure or the sensor|G\n" +
        "P2263|Turbo pressure control|A split hose, a stuck turbo control or a worn turbo|G\n" +
        "P2270|Rear oxygen sensor stuck on too little fuel|An exhaust leak or the sensor|N\n" +
        "P2271|Rear oxygen sensor stuck on too much fuel|Too much fuel or the sensor|N\n" +
        "P2452|Diesel particle filter pressure sensor|The sensor, its hoses or wiring|G\n" +
        "P2453|Diesel particle filter pressure reads wrong|The sensor, its hoses or a full filter|G\n" +
        "P2463|Diesel particle filter is full of soot|Many short trips. The car's manual says how to clean the filter by driving|D\n" +
        "P20EE|Exhaust cleaning with AdBlue works poorly|Old or wrong AdBlue, its injector or a sensor|E\n" +
        "C0035|Wheel speed sensor, front left|The sensor, dirt on it or its wiring|B\n" +
        "C0040|Wheel speed sensor, front right|The sensor, dirt on it or its wiring|B\n" +
        "C0045|Wheel speed sensor, rear left|The sensor, dirt on it or its wiring|B\n" +
        "C0050|Wheel speed sensor, rear right|The sensor, dirt on it or its wiring|B\n" +
        "U0001|The car's data network|Low battery voltage, wiring or a faulty computer|W\n" +
        "U0073|The car's data network is off|Low battery voltage, wiring or a faulty computer|W\n" +
        "U0100|No contact with the engine computer|Low battery voltage, a fuse, wiring or the computer|W\n" +
        "U0101|No contact with the gearbox computer|Low battery voltage, a fuse, wiring or the computer|X\n" +
        "U0121|No contact with the ABS computer|Low battery voltage, a fuse, wiring or the computer|B\n" +
        "U0131|No contact with the power steering|Low battery voltage, a fuse, wiring or the computer|Z\n" +
        "U0140|No contact with the body computer|Low battery voltage, a fuse, wiring or the computer|W\n" +
        "U0151|No contact with the airbag computer|Low battery voltage, a fuse, wiring or the computer|A\n" +
        "U0155|No contact with the instruments|Low battery voltage, a fuse, wiring or the instruments|N\n";

    private static Map<String, String[]> known;

    private Faults() {}

    static final class Fault {
        String title, causes, drive;
        /** To be shown in the warning colour. */
        boolean serious;
        boolean known;
    }

    static synchronized Fault of(String shown) {
        String code = shown.endsWith("?") ? shown.substring(0, shown.length() - 1) : shown;
        if (known == null) {
            known = new HashMap<>();
            for (String l : ALL.split("\n")) { String[] a = l.split("\\|"); known.put(a[0], a); }
        }
        String[] a = known.get(code);
        if (a == null) a = numbered(code);
        Fault f = new Fault();
        f.known = a != null;
        char how;
        if (a != null) {
            f.title = a[1];
            f.causes = a[2] + ".";
            how = a[3].charAt(0);
        } else {
            f.title = Elm.about(code);
            boolean own = f.title.startsWith("Set by");
            if (own) f.title = "A code of the car's maker";
            f.causes = own ? "Only the maker says what it means. Search for the code together with your car's name and year." : "Car Home has no explanation for this one. Search for the code together with your car's name and year.";
            char k = code.charAt(0);
            how = k == 'C' ? 'B' : k == 'B' ? 'A' : k == 'U' ? 'W' : code.startsWith("P07") || code.startsWith("P08") || code.startsWith("P09") ? 'X' : 'U';
        }
        f.drive = drive(how);
        f.serious = "SMOBAZCFTKVHQ".indexOf(how) >= 0;
        return f;
    }

    /** The families where the last digits name the cylinder or the gear. */
    private static String[] numbered(String code) {
        if (!code.matches("P0[237][0-9][0-9]")) return null;
        int n = Integer.parseInt(code.substring(1));
        if (n >= 201 && n <= 212) return new String[] {code, "Fuel injector of cylinder " + (n - 200) + ", electrical", "The injector, its plug or wiring", "M"};
        if (n >= 301 && n <= 312) return new String[] {code, "Cylinder " + (n - 300) + " misfires", "A worn spark plug, its ignition coil, the injector or low compression", "M"};
        if (n >= 351 && n <= 362) return new String[] {code, "Ignition coil " + (n - 350) + ", electrical", "The coil, its plug or wiring", "M"};
        if (n >= 731 && n <= 735) return new String[] {code, "Wrong ratio in gear " + (n - 730), "Low or old gearbox oil, a valve or slipping parts", "X"};
        return null;
    }

    private static String drive(char how) {
        switch (how) {
            case 'S': return "No. Stop as soon as it is safe and switch the engine off. Get help before you drive on.";
            case 'H': return "Stop where it is safe and let it cool. Then drive gently to a workshop.";
            case 'M': return "Only gently, and to a workshop soon. If the engine light blinks, slow down and stop: driving on can ruin the catalytic converter.";
            case 'C': return "Better not far. If the chain or belt slips further, it can destroy the engine. Ask a workshop first.";
            case 'F': return "Not if you smell fuel. Otherwise gently to a workshop: the engine may stop while you drive.";
            case 'P': return "Carefully, to a workshop soon. The engine may lose power, stop or not start again.";
            case 'T': return "Yes, but watch the temperature, as the car's gauge may be wrong. If it climbs into the red, stop and let it cool.";
            case 'O': return "Check the oil level first. If the red oil light is on, stop and switch the engine off.";
            case 'V': return "Only a short way. If the battery isn't charged, the car stops when it is empty.";
            case 'Q': return "Only a short way. Too much voltage can damage the battery and the electronics.";
            case 'E': return "Yes for now. If the car counts down the distance left, have it fixed before zero: it may not start again.";
            case 'B': return "Carefully. Normal braking usually works, but ABS and stability control may not. If the pedal feels wrong or a red brake light is on, don't drive.";
            case 'K': return "Only when the brake lights work. Ask someone to look while you press the pedal.";
            case 'A': return "The car drives, but the airbags may not work. Have it checked soon.";
            case 'Z': return "Only if the steering feels normal. It can suddenly become heavy.";
            case 'X': return "Gently, and to a workshop soon. If it slips, jerks or stays in one gear, don't go far.";
            case 'W': return "If everything works normally, yes, to a workshop. If warning lights stay on or something fails, don't go far.";
            case 'D': return "Yes, but don't wait. A filter that fills up further can cut the power and is expensive.";
            case 'L': return "Yes. Don't trust the fuel gauge: fill up early.";
            case 'G': return "Usually yes, gently. Have it checked in the next days. If the engine light blinks or it runs badly, stop.";
            case 'N': return "Usually yes. Have it checked when you can.";
            default: return "If the car drives normally, usually yes. If a red light is on, the engine light blinks or it runs badly, stop.";
        }
    }

    /** For the tests. */
    static String[] codes() { String[] l = ALL.split("\n"), out = new String[l.length]; for (int i = 0; i < l.length; i++) out[i] = l[i].substring(0, l[i].indexOf('|')); return out; }
}
