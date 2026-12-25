// Item ESP for your own world: coloured ring, names and distances of dropped items.
// Toggle: /scriptevent apollon:itemesp <0|1> <r> <g> <b>   (colour 0..1)
import { MolangVariableMap, system, world } from "@minecraft/server";

const RANGE = 32;
const KEY = "apollon:itemesp";

system.afterEvents.scriptEventReceive.subscribe(({ id, message }) => {
  if (id === KEY) world.setDynamicProperty(KEY, message);
});

system.runInterval(() => {
  const [on, red = 0.66, green = 0.33, blue = 0.97] = String(world.getDynamicProperty(KEY) ?? "0").split(" ").map(Number);
  if (!on) return;
  const color = new MolangVariableMap();
  color.setColorRGB("variable.color", { red, green, blue });
  for (const player of world.getAllPlayers()) {
    const found = [];
    for (const entity of player.dimension.getEntities({ type: "minecraft:item", location: player.location, maxDistance: RANGE })) {
      const stack = entity.getComponent("minecraft:item")?.itemStack;
      if (!stack) continue;
      const { x, y, z } = entity.location;
      found.push({ stack, x, y, z, distance: Math.hypot(x - player.location.x, y - player.location.y, z - player.location.z) });
    }
    found.sort((a, b) => a.distance - b.distance);
    for (const item of found.slice(0, 20)) {
      for (let i = 0; i < 8; i++) {
        const a = (i * Math.PI) / 4;
        try {
          player.spawnParticle("apollon:glow", { x: item.x + 0.35 * Math.cos(a), y: item.y + 0.25, z: item.z + 0.35 * Math.sin(a) }, color);
        } catch {
          // unloaded chunk
        }
      }
    }
    if (!found.length) continue;
    const lines = [];
    for (const item of found.slice(0, 6)) {
      if (lines.length) lines.push({ text: "\n" });
      lines.push({ translate: item.stack.localizationKey }, { text: ` x${item.stack.amount} - ${item.distance.toFixed(1)} м` });
    }
    player.onScreenDisplay.setActionBar({ rawtext: lines });
  }
}, 5);
