package pl.cuyer.rusthub.data.electricity

import pl.cuyer.rusthub.domain.model.electricity.ElectricityComponent
import pl.cuyer.rusthub.domain.model.electricity.IndustrialParts
import pl.cuyer.rusthub.domain.model.electricity.IoKind
import pl.cuyer.rusthub.domain.model.electricity.IoKind.FLUID
import pl.cuyer.rusthub.domain.model.electricity.IoPort
import pl.cuyer.rusthub.domain.model.electricity.PortDirection.INPUT
import pl.cuyer.rusthub.domain.model.electricity.PortDirection.OUTPUT

/** Catalog items for engine tests: doc §2's rows, plus synthetic ones no class claims. */
object CatalogFixtures {

    private val E = setOf(IoKind.ELECTRIC)
    private val F = setOf(IoKind.FLUID)
    private val EF = setOf(IoKind.ELECTRIC, FLUID)
    private val I = setOf(IoKind.INDUSTRIAL)
    private val EI = setOf(IoKind.ELECTRIC, IoKind.INDUSTRIAL)

    /** Builds as the generic source, the port of `ElectricGenerator` (doc §3.7). */
    val genericSource = ElectricityComponent(
        shortName = "test.source",
        name = "Test Source",
        iconUrl = null,
        kinds = setOf(IoKind.ELECTRIC),
        consumption = null,
        generation = 100,
        ports = listOf(
            IoPort("Power Out A", OUTPUT, IoKind.ELECTRIC),
            IoPort("Power Out B", OUTPUT, IoKind.ELECTRIC),
        ),
    )

    /** Builds as the plain `IOEntity` consumer. */
    val genericConsumer = ElectricityComponent(
        shortName = "test.consumer",
        name = "Test Consumer",
        iconUrl = null,
        kinds = setOf(IoKind.ELECTRIC),
        consumption = 5,
        generation = null,
        ports = listOf(
            IoPort("Power In", INPUT, IoKind.ELECTRIC),
            IoPort("Power Out", OUTPUT, IoKind.ELECTRIC),
        ),
    )

    // The industrial parts' rows, from the catalog export (doc §11).
    val industrialConveyor = item(
        "industrial.conveyor", "Industrial Conveyor", EI, 1, null,
        inp("Industrial Input", IoKind.INDUSTRIAL), inp("Power In"), inp("Turn On"),
        inp("Turn Off"), out("Industrial Output", IoKind.INDUSTRIAL), out("Passthrough"),
        out("Filter Fail"), out("Filter Pass"),
    )
    val storageAdaptor = item(
        "storageadaptor", "Storage Adaptor", EI, 1, null,
        inp("Industrial In", IoKind.INDUSTRIAL), inp("Power In"),
        out("Industrial Out", IoKind.INDUSTRIAL), out("Passthrough"),
    )
    val industrialSplitter = item(
        "industrial.splitter", "Industrial Splitter", I, null, null,
        inp("Industrial In", IoKind.INDUSTRIAL), out("Industrial Out 1", IoKind.INDUSTRIAL),
        out("Industrial Out 2", IoKind.INDUSTRIAL), out("Industrial Out 3", IoKind.INDUSTRIAL),
    )
    val industrialCombiner = item(
        "industrial.combiner", "Industrial Combiner", I, null, null,
        inp("Industrial In 1", IoKind.INDUSTRIAL), inp("Industrial In 2", IoKind.INDUSTRIAL),
        inp("Industrial In 3", IoKind.INDUSTRIAL), out("Industrial Out", IoKind.INDUSTRIAL),
    )

    /** The four stage 1 containers, as the app builds them from the storage lists. */
    val containers: List<ElectricityComponent> = IndustrialParts.containerComponents(
        TestStorage.catalog,
        mapOf(storageAdaptor.shortName to storageAdaptor),
    )
    val woodBox = containers.single { it.shortName == "box.wooden" }
    val largeWoodBox = containers.single { it.shortName == "box.wooden.large" }
    val furnace = containers.single { it.shortName == "furnace" }
    val largeFurnace = containers.single { it.shortName == "furnace.large" }
    /** The Electric Furnace as a container part, over the plain io item of the same name. */
    val electricFurnaceContainer = containers.single { it.shortName == "electric.furnace" }

    // Doc §2's rows that are not hidden, generated from the catalog export.
    val autoturret = item(
        "autoturret", "Auto Turret", E, 10, null,
        inp("Power In"), out("Has Target"), out("Low Ammo"), out("No Ammo"),
    )

    val boombox = item(
        "boombox", "Boom Box", E, 10, null,
        inp("Power In"), inp("Toggle Play"), out("Audio Out"),
    )

    val cctvCamera = item(
        "cctv.camera", "CCTV Camera", E, 3, null,
        inp("Power In"),
    )

    val ceilinglight = item(
        "ceilinglight", "Ceiling Light", E, 2, null,
        inp("Power In"), out("Passthrough"),
    )

    val connectedSpeaker = item(
        "connected.speaker", "Connected Speaker", E, 1, null,
        inp("Power/Audio In"), out("Audio Passthrough"),
    )

    val discoball = item(
        "discoball", "Disco Ball", E, 1, null,
        inp("Power"), out("Passthrough"),
    )

    val discofloor = item(
        "discofloor", "Disco Floor", E, 1, null,
        inp("Audio In"), out("Audio Passthrough"),
    )

    val electricAndswitch = item(
        "electric.andswitch", "AND Switch", E, null, null,
        inp("Input A"), inp("Input B"), out("Power Out"),
    )

    val electricAudioalarm = item(
        "electric.audioalarm", "Audio Alarm", E, 1, null,
        inp("Power In"),
    )

    val electricBatteryRechargableLarge = item(
        "electric.battery.rechargable.large", "Large Rechargeable Battery", E, null, null,
        inp("Power In"), out("Power Output"), out("Fully Charged"),
    )

    val electricBatteryRechargableMedium = item(
        "electric.battery.rechargable.medium", "Medium Rechargeable Battery", E, null, null,
        inp("Power In"), out("Power Output"), out("Fully Charged"),
    )

    val electricBatteryRechargableSmall = item(
        "electric.battery.rechargable.small", "Small Rechargeable Battery", E, null, null,
        inp("Power In"), out("Power Output"), out("Fully Charged"),
    )

    val electricBlocker = item(
        "electric.blocker", "Blocker", E, null, null,
        inp("Power In"), inp("Block Passthrough"), out("Power Out"),
    )

    val electricBulbstringlights = item(
        "electric.bulbstringlights", "Bulb String Lights", E, 5, null,
        inp("Power In"), out("Passthrough"),
    )

    val electricButton = item(
        "electric.button", "Button", E, null, 2,
        inp("Power In"), out("Power Out"),
    )

    val electricCabletunnel = item(
        "electric.cabletunnel", "Cable Tunnel", E, 1, null,
        inp("Tunnel 1 In"), inp("Tunnel 2 In"), inp("Tunnel 3 In"), inp("Tunnel 4 In"),
        out("Tunnel 1 Out"), out("Tunnel 2 Out"), out("Tunnel 3 Out"), out("Tunnel 4 Out"),
    )

    val electricChandelier = item(
        "electric.chandelier", "Chandelier", E, 4, null,
        inp("Power In"), out("Passthrough"),
    )

    val electricCounter = item(
        "electric.counter", "Counter", E, null, null,
        inp("Power In"), inp("Increment Counter"), inp("Decrement Counter"), inp("Reset Counter"),
        out("Passthrough"),
    )

    val electricDigitalclock = item(
        "electric.digitalclock", "Digital Clock", E, 1, null,
        inp("Power In"), out("Power Out"),
    )

    val electricDoorcontroller = item(
        "electric.doorcontroller", "Door Controller", E, 1, null,
        inp("Power In"), inp("Open"), inp("Close"), out("Passthrough"),
    )

    val electricFairylights = item(
        "electric.fairylights", "Fairy Lights", E, 5, null,
        inp("Power In"), out("Passthrough"),
    )

    val electricFlasherlight = item(
        "electric.flasherlight", "Flasher Light", E, 1, null,
        inp("Power In"), out("Passthrough"),
    )

    val electricFluorescentlight = item(
        "electric.fluorescentlight", "Fluorescent Light", E, 1, null,
        inp("Power In"), out("Passthrough"),
    )

    val electricFluorescentlightCeiling = item(
        "electric.fluorescentlight.ceiling", "Ceiling Fluorescent Light", E, 2, null,
        inp("Power In"), out("Passthrough"),
    )

    val electricFuelgeneratorSmall = item(
        "electric.fuelgenerator.small", "Small Generator", E, null, 40,
        inp("Force Start"), inp("Force Stop"), out("Power Out"),
    )

    val electricFurnace = item(
        "electric.furnace", "Electric Furnace", E, 3, null,
        inp("Power In"),
    )

    val electricGeneratorSmall = item(
        "electric.generator.small", "Test Generator", E, null, 100,
        out("Power Output 1"), out("Power Output 2"), out("Power Output 3"),
    )

    val electricHbhfsensor = item(
        "electric.hbhfsensor", "HBHF Sensor", E, 1, null,
        inp("Power In"), out("Power Out"),
    )

    val electricHeater = item(
        "electric.heater", "Electric Heater", E, 3, null,
        inp("Power In"), out("Passthrough"),
    )

    val electricIgniter = item(
        "electric.igniter", "Igniter", E, 2, null,
        inp("Power In"),
    )

    val electricLaserdetector = item(
        "electric.laserdetector", "Laser Detector", E, 1, null,
        inp("Power In"), out("Power Out"),
    )

    val electricOrswitch = item(
        "electric.orswitch", "OR Switch", E, null, null,
        inp("Input A"), inp("Input B"), out("Power Out"),
    )

    val electricPressurepad = item(
        "electric.pressurepad", "Pressure Pad", E, null, null,
        inp("Power In"), out("Power Out"),
    )

    val electricRandomSwitch = item(
        "electric.random.switch", "RAND Switch", E, null, null,
        inp("Power In"), inp("Set"), inp("Reset"), out("Power Out"),
    )

    val electricRfBroadcaster = item(
        "electric.rf.broadcaster", "RF Broadcaster", E, 1, null,
        inp("Power In"),
    )

    val electricRfReceiver = item(
        "electric.rf.receiver", "RF Receiver", E, 1, null,
        inp("Power In"), out("Power Out"),
    )

    val electricSeismicsensor = item(
        "electric.seismicsensor", "Seismic Sensor", E, 1, null,
        inp("Power In"), out("Power Out"),
    )

    val electricSimplelight = item(
        "electric.simplelight", "Simple Light", E, 1, null,
        inp("Power In"), out("Passthrough"),
    )

    val electricSirenlight = item(
        "electric.sirenlight", "Siren Light", E, 1, null,
        inp("Power In"), out("Passthrough"),
    )

    val electricSolarpanelLarge = item(
        "electric.solarpanel.large", "Large Solar Panel", E, null, 20,
        out("Electric Output"),
    )

    val electricSplitter = item(
        "electric.splitter", "Splitter", E, null, null,
        inp("Power In"), out("Power Out 1"), out("Power Out 2"), out("Power Out 3"),
    )

    val electricSpotlight = item(
        "electric.spotlight", "Spot Light", E, 5, null,
        inp("Power In"), out("Passthrough"),
    )

    val electricSpotlightTripod = item(
        "electric.spotlight.tripod", "Tripod Spot Light", E, 5, null,
        inp("Power In"), out("Passthrough"),
    )

    val electricSprinkler = item(
        "electric.sprinkler", "Sprinkler", F, 120, null,
        inp("Water In", FLUID), out("Passthrough", FLUID),
    )

    val electricSwitch = item(
        "electric.switch", "Switch", E, null, null,
        inp("Power In"), inp("Switch On"), inp("Switch Off"), out("Power Out"),
    )

    val electricTablelight = item(
        "electric.tablelight", "Electric Table Lamp", E, 1, null,
        inp("Power In"), out("Passthrough"),
    )

    val electricTeslacoil = item(
        "electric.teslacoil", "Tesla Coil", E, 25, null,
        inp("Power In"),
    )

    val electricTimer = item(
        "electric.timer", "Timer", E, null, null,
        inp("Power In"), inp("Toggle On"), out("Power Out"),
    )

    val electricWallcabinet = item(
        "electric.wallcabinet", "Wall Cabinet", E, 1, null,
        inp("Power In"), out("Passthrough"),
    )

    val electricXorswitch = item(
        "electric.xorswitch", "XOR Switch", E, null, null,
        inp("Input A"), inp("Input B"), out("Power Out"),
    )

    val electricalBranch = item(
        "electrical.branch", "Electrical Branch", E, null, null,
        inp("Power In"), out("Power Out"), out("Branch Out"),
    )

    val electricalCombiner = item(
        "electrical.combiner", "Root Combiner", E, null, null,
        inp("Root Power 1"), inp("Root Power 2"), out("Combined Power Out"),
    )

    val electricalMemorycell = item(
        "electrical.memorycell", "Memory Cell", E, null, null,
        inp("Power In"), inp("Set"), inp("Reset"), inp("Toggle"), out("Output"),
        out("Inverted Output"),
    )

    val elevator = item(
        "elevator", "Elevator", E, 5, null,
        inp("Call Elevator"), inp("Call Elevator"), inp("Power In"),
    )

    val fluidCombiner = item(
        "fluid.combiner", "Fluid Combiner", F, null, null,
        inp("Water In 1", FLUID), inp("Water In 2", FLUID), inp("Water In 3", FLUID),
        out("Water Out", FLUID),
    )

    val fluidSplitter = item(
        "fluid.splitter", "Fluid Splitter", F, null, null,
        inp("Water In", FLUID), out("Water Out 1", FLUID), out("Water Out 2", FLUID),
        out("Water Out 3", FLUID),
    )

    val fluidSwitch = item(
        "fluid.switch", "Fluid Switch & Pump", EF, null, null,
        inp("Fluid Input", FLUID), inp("Toggle"), inp("Pump Power"), out("Fluid Output", FLUID),
    )

    val fogmachine = item(
        "fogmachine", "Fogger-3000", E, null, null,
        inp("Toggle"), inp("Turn On"), inp("Turn Off"),
    )

    val fridge = item(
        "fridge", "Fridge", E, 5, null,
        inp("Power In"),
    )

    val gamesroomMinifridge = item(
        "gamesroom.minifridge", "Bar Games Minifridge", E, 2, null,
        inp("Power In"),
    )

    val generatorBiofuel = item(
        "generator.biofuel", "Biofuel Generator", E, 5, null,
        inp("Power In"), out("Needs Stirring"),
    )

    val generatorWater = item(
        "generator.water", "Water Wheel", E, null, 30,
        out("Power Out"),
    )

    val generatorWindScrap = item(
        "generator.wind.scrap", "Wind Turbine", E, null, 150,
        out("Power Out"),
    )

    val gunrackHorizontal = item(
        "gunrack.horizontal", "Horizontal Weapon Rack", E, 1, null,
        inp("Power In"), out("Passthrough"),
    )

    val gunrackTallHorizontal = item(
        "gunrack_tall.horizontal", "Tall Weapon Rack", E, 1, null,
        inp("Power In"), out("Passthrough"),
    )

    val gunrackWideHorizontal = item(
        "gunrack_wide.horizontal", "Wide Weapon Rack", E, 1, null,
        inp("Power In"), out("Passthrough"),
    )

    val hitchtroughcombo = item(
        "hitchtroughcombo", "Hitch & Trough", F, null, null,
        inp("Water In", FLUID),
    )

    val industrialElectricFurnace = item(
        "industrial.electric.furnace", "Industrial Electric Furnace", E, 3, null,
        inp("Power In"),
    )

    val industrialWallLight = item(
        "industrial.wall.light", "Industrial Wall Light", E, 1, null,
        inp("Power In"), out("Passthrough"),
    )

    val industrialWallLightBlue = item(
        "industrial.wall.light.blue", "Blue Industrial Wall Light", E, 1, null,
        inp("Power In"), out("Passthrough"),
    )

    val industrialWallLightGreen = item(
        "industrial.wall.light.green", "Green Industrial Wall Light", E, 1, null,
        inp("Power In"), out("Passthrough"),
    )

    val industrialWallLightRed = item(
        "industrial.wall.light.red", "Red Industrial Wall Light", E, 1, null,
        inp("Power In"), out("Passthrough"),
    )

    val jukebox = item(
        "jukebox", "Jukebox", E, 10, null,
        inp("Power In"), inp("Toggle Play"), out("Audio Out"),
    )

    val laserlight = item(
        "laserlight", "Laser Light", E, 1, null,
        inp("Power/Audio In"), out("Audio Passthrough"),
    )

    val microphonestand = item(
        "microphonestand", "Microphone Stand", E, 5, null,
        inp("Power In"), out("Audio Out"),
    )

    val miniFridge = item(
        "mini fridge", "Mini Fridge", E, 2, null,
        inp("Power In"),
    )

    val modularcarlift = item(
        "modularcarlift", "Modular Car Lift", E, 5, null,
        inp("Power In"),
    )

    val neonsigntr = item(
        "neonsigntr", "Twitch Rivals Neon Sign", E, 1, null,
        inp("Power In"), out("Passthrough"),
    )

    val paintabletargetReactive = item(
        "paintabletarget.reactive", "Paintable Reactive Target", E, 1, null,
        inp("Power In"), inp("Reset"), inp("Lower"), out("Power Out"),
    )

    val poweredWaterPurifier = item(
        "powered.water.purifier", "Powered Water Purifier", EF, 5, null,
        inp("Water In", FLUID), inp("Power In"), out("Water Out", FLUID),
    )

    val ptzCctvCamera = item(
        "ptz.cctv.camera", "PTZ CCTV Camera", E, 3, null,
        inp("Power In"),
    )

    val samsite = item(
        "samsite", "SAM Site", E, 25, null,
        inp("Power In"), inp("Invert Mode"), out("Has Target"), out("Low Ammo"), out("No Ammo"),
        out("Passthrough"),
    )

    val searchlight = item(
        "searchlight", "Search Light", E, 10, null,
        inp("Power In"), out("Passthrough"),
    )

    val signNeon125x125 = item(
        "sign.neon.125x125", "Small Neon Sign", E, 2, null,
        inp("Power In"), out("Passthrough"),
    )

    val signNeon125x215 = item(
        "sign.neon.125x215", "Medium Neon Sign", E, 4, null,
        inp("Power In"), out("Passthrough"),
    )

    val signNeon125x215Animated = item(
        "sign.neon.125x215.animated", "Medium Animated Neon Sign", E, 5, null,
        inp("Power In"), inp("Frame 1"), inp("Frame 2"), inp("Frame 3"), out("Passthrough"),
    )

    val signNeonXl = item(
        "sign.neon.xl", "Large Neon Sign", E, 6, null,
        inp("Electric Input"), out("Passthrough"),
    )

    val signNeonXlAnimated = item(
        "sign.neon.xl.animated", "Large Animated Neon Sign", E, 7, null,
        inp("Power In"), inp("Frame 1"), inp("Frame 2"), inp("Frame 3"), inp("Frame 4"),
        inp("Frame 5"), out("Passthrough"),
    )

    val smartAlarm = item(
        "smart.alarm", "Smart Alarm", E, 1, null,
        inp("Power In"), out("Power Out"),
    )

    val smartSwitch = item(
        "smart.switch", "Smart Switch", E, null, null,
        inp("Power In"), inp("Switch On"), inp("Switch Off"), out("Power Out"),
    )

    val snowmachine = item(
        "snowmachine", "Snow Machine", E, null, null,
        inp("Toggle"), inp("Turn On"), inp("Turn Off"),
    )

    val soundlight = item(
        "soundlight", "Sound Light", E, 1, null,
        inp("Power/Audio In"), out("Audio Passthrough"),
    )

    val spookyspeaker = item(
        "spookyspeaker", "Spooky Speaker", E, null, null,
        inp("Turn On"), inp("Turn Off"),
    )

    val storageMonitor = item(
        "storage.monitor", "Storage Monitor", E, 1, null,
        inp("Power In"), out("Power Out"), out("Passthrough"),
    )

    val strobelight = item(
        "strobelight", "Strobe Light", E, null, null,
        inp("Toggle"), inp("Turn On"), inp("Turn Off"),
    )

    val targetReactive = item(
        "target.reactive", "Reactive Target", E, 1, null,
        inp("Power In"), inp("Reset"), inp("Lower"), out("Power Out"),
    )

    val telephone = item(
        "telephone", "Telephone", E, 1, null,
        inp("Power In"), out("Call Passthrough"),
    )

    val vendingMachine = item(
        "vending.machine", "Vending Machine", E, 5, null,
        inp("[Fridge] Power In"),
    )

    val waterBarrel = item(
        "water.barrel", "Water Barrel", F, null, null,
        inp("Water In", FLUID), out("Water Out", FLUID),
    )

    val waterCatcherLarge = item(
        "water.catcher.large", "Large Water Catcher", F, null, null,
        inp("Water In", FLUID), out("Water Out", FLUID),
    )

    val waterCatcherSmall = item(
        "water.catcher.small", "Small Water Catcher", F, null, null,
        inp("Water In", FLUID), out("Water Out", FLUID),
    )

    val waterPurifier = item(
        "water.purifier", "Water Purifier", F, null, null,
        inp("Water In", FLUID), out("Water Out", FLUID),
    )

    val waterpump = item(
        "waterpump", "Water Pump", EF, 5, 510,
        inp("Power In"), out("Water Output", FLUID),
    )

    val xmasLightstringAdvanced = item(
        "xmas.lightstring.advanced", "Deluxe Christmas Lights", E, 5, null,
        inp("Power In"), out("Passthrough"),
    )

    val all: Map<String, ElectricityComponent> =
        listOf(
            genericSource,
            genericConsumer,
            industrialConveyor,
            storageAdaptor,
            industrialSplitter,
            industrialCombiner,
            autoturret,
            boombox,
            cctvCamera,
            ceilinglight,
            connectedSpeaker,
            discoball,
            discofloor,
            electricAndswitch,
            electricAudioalarm,
            electricBatteryRechargableLarge,
            electricBatteryRechargableMedium,
            electricBatteryRechargableSmall,
            electricBlocker,
            electricBulbstringlights,
            electricButton,
            electricCabletunnel,
            electricChandelier,
            electricCounter,
            electricDigitalclock,
            electricDoorcontroller,
            electricFairylights,
            electricFlasherlight,
            electricFluorescentlight,
            electricFluorescentlightCeiling,
            electricFuelgeneratorSmall,
            electricFurnace,
            electricGeneratorSmall,
            electricHbhfsensor,
            electricHeater,
            electricIgniter,
            electricLaserdetector,
            electricOrswitch,
            electricPressurepad,
            electricRandomSwitch,
            electricRfBroadcaster,
            electricRfReceiver,
            electricSeismicsensor,
            electricSimplelight,
            electricSirenlight,
            electricSolarpanelLarge,
            electricSplitter,
            electricSpotlight,
            electricSpotlightTripod,
            electricSprinkler,
            electricSwitch,
            electricTablelight,
            electricTeslacoil,
            electricTimer,
            electricWallcabinet,
            electricXorswitch,
            electricalBranch,
            electricalCombiner,
            electricalMemorycell,
            elevator,
            fluidCombiner,
            fluidSplitter,
            fluidSwitch,
            fogmachine,
            fridge,
            gamesroomMinifridge,
            generatorBiofuel,
            generatorWater,
            generatorWindScrap,
            gunrackHorizontal,
            gunrackTallHorizontal,
            gunrackWideHorizontal,
            hitchtroughcombo,
            industrialElectricFurnace,
            industrialWallLight,
            industrialWallLightBlue,
            industrialWallLightGreen,
            industrialWallLightRed,
            jukebox,
            laserlight,
            microphonestand,
            miniFridge,
            modularcarlift,
            neonsigntr,
            paintabletargetReactive,
            poweredWaterPurifier,
            ptzCctvCamera,
            samsite,
            searchlight,
            signNeon125x125,
            signNeon125x215,
            signNeon125x215Animated,
            signNeonXl,
            signNeonXlAnimated,
            smartAlarm,
            smartSwitch,
            snowmachine,
            soundlight,
            spookyspeaker,
            storageMonitor,
            strobelight,
            targetReactive,
            telephone,
            vendingMachine,
            waterBarrel,
            waterCatcherLarge,
            waterCatcherSmall,
            waterPurifier,
            waterpump,
            xmasLightstringAdvanced,
            TestPulseSource.component,
            TestTank.component,
            TestLever.component,
            TestTap.component,
            TestTap.big,
        ).plus(containers).associateBy { it.shortName }

    private fun inp(name: String, kind: IoKind = IoKind.ELECTRIC) = IoPort(name, INPUT, kind)

    private fun out(name: String, kind: IoKind = IoKind.ELECTRIC) = IoPort(name, OUTPUT, kind)

    private fun item(
        shortName: String,
        name: String,
        kinds: Set<IoKind>,
        consumption: Int?,
        generation: Int?,
        vararg ports: IoPort,
    ) = ElectricityComponent(shortName, name, null, kinds, consumption, generation, ports.toList())
}
