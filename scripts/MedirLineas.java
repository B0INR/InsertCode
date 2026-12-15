import com.sun.jdi.*;
import com.sun.jdi.connect.*;
import com.sun.jdi.event.*;
import com.sun.jdi.request.*;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;

/**
 * Medición auxiliar sin dependencias externas. El control formal de Gradle utiliza JaCoCo.
 * Recibe el directorio de clases del módulo compilado con -g y los casos sin JUnit.
 */
public class MedirLineas {
    public static void main(String[] args) throws Exception {
        Path carpeta = Paths.get(args[0]).toAbsolutePath();
        Set<String> faltantes;
        try (Stream<Path> archivos = Files.list(carpeta.resolve("negocio"))) {
            faltantes = archivos.map(a -> a.getFileName().toString())
                .filter(n -> n.endsWith(".class") && !n.startsWith("Casos"))
                .map(n -> "negocio." + n.substring(0, n.length() - 6)).collect(Collectors.toSet());
        }
        LaunchingConnector conector = Bootstrap.virtualMachineManager().defaultConnector();
        Map<String, Connector.Argument> parametros = conector.defaultArguments();
        parametros.get("main").setValue("negocio.Casos");
        parametros.get("options").setValue("-cp \"" + carpeta + "\"");
        VirtualMachine vm = conector.launch(parametros);
        Process proceso = vm.process();
        try {
            EventRequestManager gestor = vm.eventRequestManager();
            ClassPrepareRequest carga = gestor.createClassPrepareRequest();
            carga.addClassFilter("negocio.*");
            carga.enable();
            Set<String> total = new TreeSet<>(), vistas = new TreeSet<>();
            boolean activa = true;
            while (activa) {
                EventSet eventos = vm.eventQueue().remove(30000);
                if (eventos == null) throw new IllegalStateException("Se agotó el tiempo.");
                for (Event evento : eventos) {
                    if (evento instanceof ClassPrepareEvent) {
                        ReferenceType tipo = ((ClassPrepareEvent) evento).referenceType();
                        if (!faltantes.remove(tipo.name())) continue;
                        for (Location lugar : tipo.allLineLocations()) {
                            total.add(lugar.sourceName() + "/" + lugar.lineNumber());
                            BreakpointRequest punto = gestor.createBreakpointRequest(lugar);
                            punto.addCountFilter(1);
                            punto.enable();
                        }
                    } else if (evento instanceof BreakpointEvent) {
                        Location lugar = ((BreakpointEvent) evento).location();
                        vistas.add(lugar.sourceName() + "/" + lugar.lineNumber());
                    } else if (evento instanceof VMDeathEvent || evento instanceof VMDisconnectEvent) {
                        activa = false;
                    }
                }
                if (activa) eventos.resume();
            }
            proceso.getInputStream().transferTo(System.out);
            proceso.getErrorStream().transferTo(System.err);
            if (proceso.waitFor() != 0) throw new IllegalStateException("Falló un caso.");
            if (!faltantes.isEmpty()) throw new IllegalStateException("Hay clases sin medir " + faltantes);
            if (total.isEmpty()) throw new IllegalStateException("Compila con la opción -g");
            System.out.printf("Líneas ejecutadas en negocio: %d/%d (%.2f%%)%n",
                vistas.size(), total.size(), 100.0 * vistas.size() / total.size());
            total.removeAll(vistas);
            System.out.println("Sin ejecutar " + total);
        } finally {
            proceso.destroy();
        }
    }
}
