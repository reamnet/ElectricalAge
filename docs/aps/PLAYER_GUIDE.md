# Advanced Power Systems V1 player guide

## Recover overhead wire

Right-click one pole with Wire Snips, then right-click the pole at the other end. The span comes down and survival players receive its paid wire. Both endpoints must be loaded and accessible. Sneak-right-click a pole to recover all spans attached to it. If several spans share the same pair of endpoints, the two-click action leaves them in place. Right-click in air to open the existing inventory wire-cutting menu.

## Mount warning signs

Craft an iron plate with yellow dye for a High Voltage Sign, orange for an Arc Flash Sign, white for an Authorized Personnel Only Sign, or red for a Lockout Sign. Each craft yields four signs. Mount a sign on a supported face like other six-node fixtures. The signs are passive markers.

For equipment available in the current baseline, see [voxel wiring](../voxel-cables.md), [substation commissioning](../modular-substation-commissioning.md), [compact UPS operation](../forkpatch-port/compact-ups.md) and the [nuclear player guide](../nuclear/PLAYER_GUIDE.md).

## Protect and service a circuit

- Mount the Overcurrent Protection Relay in series. Supply and load use opposite terminals. The left signal reports closed, waiting to reclose, or open. A high signal on the right opens the relay. Configure pickup, trip curve, time multiplier, instantaneous threshold and optional reclose attempts in the menu. A pickup of zero uses the 40 A default.
- Use a Lockout Padlock on a supported relay, ATS, recloser, cutout or gang switch before service. Every worker removes their own lock. Removing a lock never closes the pole or relay contacts. An enabled ATS resumes source validation once the last lock is removed.
- Use the Hook Stick at a cutout pole. On a multi-phase pole, select the output in the pole menu or aim at the cutout. An intact cartridge can open and close repeatedly. A blown or missing fuse takes a rated spare from your inventory. Its actual rating becomes the circuit's fuse rating.
- Use the Fault Indicator Pole on the 120/240 V secondary. It flashes after current above 40 A passes it and shows the peak in inspection. Sneak-use with an empty hand to clear it, or wait for more than 30 seconds of healthy voltage.
- The ATS menu retains the enable control and adds Auto, Mains, Backup and Off selections. Manual modes verify input voltage. Tolerance, transfer delay and return delay apply to its voltage and timing conditions. The output opens before a different feed connects.
