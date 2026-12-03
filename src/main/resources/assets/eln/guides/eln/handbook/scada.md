---
navigation:
  title: SCADA
  position: 9
item_ids:
  - eln:scada_monitor
  - eln:scada_transmitter
  - eln:scada_linker
---

# SCADA

<Row>
  <ItemImage id="eln:scada_monitor" />
  <ItemImage id="eln:scada_transmitter" />
  <ItemImage id="eln:scada_linker" />
</Row>

A SCADA Monitor displays up to 16 devices. Use a SCADA Linker on equipment, then use it on the monitor. The × beside a manual link removes it.

Set a nearby transmitter to the monitor's channel to report up to eight devices within two blocks of the transmitter. Matching channels work within 256 blocks in the same dimension. A device stays visible as offline for five minutes after its transmitter stops reporting.

Open the monitor to see readings and alarms. Use the arrows to page through the devices and select a contact. The ellipsis shows more readings. Switches honor access permissions, worker locks and protective trips.

An authorized reactor operator can link a reactor within 64 blocks for read-only monitoring. Each viewer needs reactor operator access.

## Trace and measure a circuit

Sneak-use an electrical cable with an empty hand for a six-second trace of the connected conductors. Use a multimeter on a native AWG cable to see its measured segment voltage drop. The Linker can also collect that specific run.

## Export Forge Energy

Feed the front of the exporter with Electrical Age power and connect the Forge Energy receiver to the back. The exporter follows receiver demand within the configured input limit and reports its reserve in FE.
