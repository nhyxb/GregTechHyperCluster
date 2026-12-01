package dev.hypercluster.common.machine;

import com.gregtechceu.gtceu.api.machine.IMachineBlockEntity;
import com.gregtechceu.gtceu.common.data.machines.GTMachineUtils;

import dev.hypercluster.common.data.TelemetryDomain;

/**
 * 0.6.6 · a telemetry demonstrator for one of the two 0.6.6 domains.
 *
 * <p>
 * The 0.1 ore washer and the 0.2 chemical reactor each got a class of their own; the four
 * single-block hosts of the metallurgy and assembly chains (arc furnace, assembler, circuit
 * assembler, laser engraver) share this one. Everything that makes them telemetry machines —
 * the IO.OUT-verified settlement and the log buffer — is inherited from {@link TelemetryMachine};
 * the only thing that differs per machine is which domain's log a settled batch deposits, and
 * that is the constructor's {@code domain}.
 */
public class DomainTelemetryMachine extends TelemetryMachine {

    private final TelemetryDomain domain;

    public DomainTelemetryMachine(IMachineBlockEntity holder, TelemetryDomain domain, int tier) {
        super(holder, tier, GTMachineUtils.defaultTankSizeFunction, domain::log);
        this.domain = domain;
    }

    /** The industrial domain whose telemetry log this machine deposits. */
    public TelemetryDomain domain() {
        return domain;
    }
}
