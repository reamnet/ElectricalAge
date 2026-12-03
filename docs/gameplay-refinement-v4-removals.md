# Electrical Age 26.3 gameplay retirement manifest

The following items remain registered at their original IDs. Existing placed devices, drops and stored items still load. Their recipes and recipe advancements were removed, and the items are hidden from the creative tab and JEI. Legacy items retain their original behavior and can still be recovered by breaking a device that already exists.

| Registered item | Descriptor key | Registered display name |
| --- | --- | --- |
| `eln:experimental_wall_outlet` | `eln:transparent_node@7968` | Experimental Wall Outlet |
| `eln:deep_baffle_recessed_light` | `eln:six_node@4140` | Deep Baffle Recessed Light |
| `eln:suspended_factory_fluorescent_light` | `eln:six_node@4125` | Suspended Factory Fluorescent Light |
| `eln:surface_linear_led_strip` | `eln:six_node@4357` | Surface Linear LED Strip |
| `eln:armored_oval_bulkhead_light` | `eln:six_node@4365` | Armored Oval Bulkhead Light |
| `eln:mini_deep_baffle_dot_light` | `eln:six_node@4385` | Mini Deep Baffle Dot Light |
| `eln:mini_eyeball_dot_spotlight` | `eln:six_node@4384` | Mini Eyeball Dot Spotlight |
| `eln:industrial_yard_area_light` | `eln:six_node@4368` | Industrial Yard Area Light |
| `eln:offset_twin_arm_parking_lot_light` | `eln:six_node@4395` | Offset Twin Arm Parking Lot Light |
| `eln:multicolor_party_wash_light` | `eln:six_node@4403` | Multicolor Party Wash Light |
| `eln:69_kv_to_12_5_kv_substation_transformer` | `eln:transparent_node@8016` | 69 kV to 12.5 kV Substation Transformer |
| `eln:230_kv_to_69_kv_substation_transformer` | `eln:transparent_node@8017` | 230 kV to 69 kV Substation Transformer |
| `eln:69_kv_three_phase_substation_disconnect` | `eln:transparent_node@8018` | 69 kV Three Phase Substation Disconnect |
| `eln:230_kv_three_phase_substation_disconnect` | `eln:transparent_node@8019` | 230 kV Three Phase Substation Disconnect |
| `eln:variable_frequency_motor_drive` | `eln:transparent_node@8069` | Variable Frequency Motor Drive |
| `eln:12_5kv_single_phase_fused_underground_feeder` | `eln:transparent_node@8033` | 12.5kV Single Phase Fused Underground Feeder |
| `eln:fused_underground_120_240v_service_pedestal` | `eln:transparent_node@8032` | Fused Underground 120/240V Service Pedestal |
| `eln:underground_service_entrance_riser` | `eln:transparent_node@8129` | Underground Service Entrance Riser |
| `eln:120_240v_underground_service_handhole` | `eln:transparent_node@8130` | 120/240V Underground Service Handhole |
| `eln:240v_incandescent_light_bulb` | `eln:shared_item@306` | 240V Incandescent Light Bulb |
| `eln:240v_fluorescent_light_bulb` | `eln:shared_item@312` | 240V Fluorescent Light Bulb |
| `eln:240v_led_light_bulb` | `eln:shared_item@303` | 240V LED Light Bulb |

## Changes to surviving recipes

- The 240 V wall outlet and 120 V six-socket strip use their own raw components. Workshop and industrial outlets now upgrade from the 240 V wall outlet.
- The Adjustable Suspended Warehouse Light uses the Thin Fluorescent Shop Light.
- The single-phase transformer pole with underground service riser uses the riser's original raw materials directly.
- Both the workshop LED recipe and the 240 V Emergency Lamp use the official 230 V LED Bulb. This recipe change preserves the emergency lamp's electrical rating.

## Remaining bulbs

| Range | Craftable bulb families |
| --- | --- |
| Fork 12 V | Incandescent, carbon, fluorescent, farming, LED, halogen |
| Fork 120 V | Incandescent, carbon, fluorescent, farming, LED, halogen |
| Fork 240 V | Carbon, farming, halogen |
| Official 48 V | Incandescent, carbon incandescent, economic, LED, and the small incandescent, small carbon incandescent and small economic variants |
| Official 230 V | Incandescent, economic, LED |

The official 230 V bulbs use the existing registry paths `eln:200v_incandescent_light_bulb`, `eln:200v_economic_light_bulb` and `eln:200v_led_bulb`. The economic bulb fills the same socket role as the retired 240 V fluorescent bulb. The official bulbs keep their own wattage, voltage and lifetime. Fixtures reading a socketed bulb continue to use that bulb's actual electrical properties, including when a legacy bulb is already installed.
