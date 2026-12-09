/*
 *  Copyright (C) <2024> <XiaoMoMi>
 *
 *  This program is free software: you can redistribute it and/or modify
 *  it under the terms of the GNU General Public License as published by
 *  the Free Software Foundation, either version 3 of the License, or
 *  any later version.
 *
 *  This program is distributed in the hope that it will be useful,
 *  but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *  GNU General Public License for more details.
 *
 *  You should have received a copy of the GNU General Public License
 *  along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package net.momirealms.customcrops.bukkit.integration.custom.nexo_r1;

import com.nexomc.nexo.api.NexoBlocks;
import com.nexomc.nexo.api.NexoFurniture;
import com.nexomc.nexo.api.NexoItems;
import com.nexomc.nexo.items.ItemBuilder;
import com.nexomc.nexo.mechanics.Mechanic;
import com.nexomc.nexo.mechanics.furniture.FurnitureMechanic;
import net.momirealms.customcrops.api.BukkitCustomCropsPlugin;
import net.momirealms.customcrops.api.core.CustomItemProvider;
import net.momirealms.customcrops.api.util.LocationUtils;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Rotation;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.checkerframework.checker.nullness.qual.Nullable;

public class NexoProvider implements CustomItemProvider {

    @Override
    public boolean removeCustomBlock(Location location) {
        Block block = location.getBlock();
        if (NexoBlocks.isCustomBlock(block)) {
            block.setType(Material.AIR, false);
            return true;
        }
        return false;
    }

    @Override
    public boolean placeCustomBlock(Location location, String id) {
        if (NexoItems.exists(id)) {
            NexoBlocks.place(id, location);
            return true;
        } else {
            return false;
        }
    }

    @Override
    public @Nullable Entity placeFurniture(Location location, String id) {
        return placeFurniture(location, id, 0f);
    }

    @Override
    public @Nullable Entity placeFurniture(Location location, String id, float yaw) {
        FurnitureMechanic furnitureMechanic = NexoFurniture.furnitureMechanic(id);
        if (furnitureMechanic != null) {
            ItemDisplay placedFurniture = furnitureMechanic.place(location, yaw, BlockFace.UP, false);
            if (placedFurniture == null) {
                BukkitCustomCropsPlugin.getInstance().getPluginLogger().warn("Furniture[" + id +"] cannot be placed for unknown reason.");
            }
            return placedFurniture;
        } else {
            BukkitCustomCropsPlugin.getInstance().getPluginLogger().warn("Furniture[" + id +"] doesn't exist. Please double check if that furniture exists.");
            return null;
        }
    }

    @Override
    public boolean replaceFurniture(Entity entity, String id) {
        if (!(entity instanceof ItemDisplay baseEntity)) return false;
        FurnitureMechanic current = NexoFurniture.furnitureMechanic(entity);
        FurnitureMechanic next = NexoFurniture.furnitureMechanic(id);
        if (current == null || next == null) return false;
        if (current.getItemID().equals(next.getItemID())) return true;
        // Same approach as Nexo's own bone meal evolution: keep the entity, switch its ID and
        // let Nexo resend item, hitboxes and lights. No despawn/respawn, so no flicker.
        // Note: don't touch Adventure components here, CustomCrops relocates Adventure.
        PersistentDataContainer pdc = baseEntity.getPersistentDataContainer();
        String previousID = pdc.get(FurnitureMechanic.Companion.getFURNITURE_KEY(), PersistentDataType.STRING);
        try {
            pdc.set(FurnitureMechanic.Companion.getFURNITURE_KEY(), PersistentDataType.STRING, next.getItemID());
            if (next.getHasEvolution()) {
                pdc.set(FurnitureMechanic.Companion.getEVOLUTION_KEY(), PersistentDataType.INTEGER, 0);
            } else {
                pdc.remove(FurnitureMechanic.Companion.getEVOLUTION_KEY());
            }
            NexoFurniture.updateFurniture(baseEntity);
            return true;
        } catch (Throwable t) {
            // fall back to remove + place
            if (previousID != null) pdc.set(FurnitureMechanic.Companion.getFURNITURE_KEY(), PersistentDataType.STRING, previousID);
            BukkitCustomCropsPlugin.getInstance().getPluginLogger().warn("Failed to switch furniture to " + id + ", respawning it instead", t);
            return false;
        }
    }

    @Override
    public boolean removeFurniture(Entity entity) {
        if (isFurniture(entity)) {
            NexoFurniture.remove(entity, null, null);
            return true;
        }
        return false;
    }

    @Override
    public @Nullable String blockID(Block block) {
        Mechanic mechanic = NexoBlocks.customBlockMechanic(block.getBlockData());
        if (mechanic == null) {
            return null;
        }
        return mechanic.getItemID();
    }

    @Override
    public @Nullable String itemID(ItemStack itemStack) {
        return NexoItems.idFromItem(itemStack);
    }

    @Override
    public @Nullable ItemStack itemStack(Player player, String id) {
        ItemBuilder builder = NexoItems.itemFromId(id);
        if (builder == null) {
            return null;
        }
        return builder.build();
    }

    @Override
    public @Nullable String furnitureID(Entity entity) {
        FurnitureMechanic mechanic = NexoFurniture.furnitureMechanic(entity);
        if (mechanic == null) {
            return null;
        }
        return mechanic.getItemID();
    }

    @Override
    public boolean isFurniture(Entity entity) {
        return NexoFurniture.isFurniture(entity);
    }
}
