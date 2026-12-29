package com.xiuming.xcore.path;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class MinecraftMoveSimulation implements MoveSimulation
{
    private final MinecraftSimWorld world;
    private final Player player;
    private MoveProfile calibrated;

    public MinecraftMoveSimulation(Player player)
    {
        this(new MinecraftSimWorld(player.level()), player);
    }

    public MinecraftMoveSimulation(MinecraftSimWorld world, Player player)
    {
        if (world == null || player == null)
        {
            throw new IllegalArgumentException("world/player 不能为 null");
        }

        this.world = world;
        this.player = player;
    }

    public MinecraftSimWorld world()
    {
        return this.world;
    }

    public Player player()
    {
        return this.player;
    }

    @Override
    public MoveState initialState()
    {
        final Player p = this.player;
        final Vec3 velocity = p.getDeltaMovement();
        return MoveState.builder()
                .pos(p.getX(), p.getY(), p.getZ())
                .velocity(velocity.x, velocity.y, velocity.z)
                .yaw(p.getYRot())
                .pitch(p.getXRot())
                .onGround(p.onGround())
                .horizontalCollision(p.horizontalCollision)
                .horizontalCollisionMinor(p.minorHorizontalCollision)
                .sprinting(p.isSprinting())
                .crouching(p.isCrouching())
                .swimming(p.isSwimming())
                .inWater(p.isInWater())
                .inLava(p.isInLava())
                .underwater(p.isUnderWater())
                .onClimbable(p.onClimbable())
                .shiftDown(p.isShiftKeyDown())
                .flying(p.getAbilities().flying)
                .fallDistance((float) p.fallDistance)
                .build();
    }

    public void setMeasuredProfile(MoveProfile profile)
    {
        this.calibrated = profile;
    }

    public void clearMeasuredProfile()
    {
        this.calibrated = null;
    }

    @Override
    public MoveProfile profile()
    {
        if (this.calibrated != null)
        {

            final boolean canSprint = this.canSprint();
            if (this.calibrated.canSprint() != canSprint)
            {
                return this.calibrated.toBuilder().canSprint(canSprint).build();
            }
            return this.calibrated;
        }
        return this.attributeProfile();
    }

    private MoveProfile attributeProfile()
    {
        final Player p = this.player;
        final MobEffectInstance jump = p.getEffect(MobEffects.JUMP_BOOST);
        final MobEffectInstance levitation = p.getEffect(MobEffects.LEVITATION);
        return MoveProfile.builder()
                .moveSpeed(this.baseMoveSpeed())
                .jumpStrength(p.getAttributeValue(Attributes.JUMP_STRENGTH))
                .jumpBoost(jump == null ? 0.0D : 0.1D * (double) (jump.getAmplifier() + 1))
                .gravity(p.getAttributeValue(Attributes.GRAVITY))
                .stepHeight(p.maxUpStep())
                .airAcceleration(0.02D)
                .sprintAirAcceleration(0.026D)
                .sneakingInputScale(p.getAttributeValue(Attributes.SNEAKING_SPEED))
                .depthStriderLevel(0.0D)
                .waterEfficiency(p.getAttributeValue(Attributes.WATER_MOVEMENT_EFFICIENCY))
                .waterEfficiencyFraction(true)
                .candidateStepHeights(true)
                .jumpKeepsVelocity(true)
                .horizontalZeroTogether(true)
                .slowFalling(p.hasEffect(MobEffects.SLOW_FALLING))
                .levitationAmplifier(levitation == null ? -1 : levitation.getAmplifier())
                .dolphinsGrace(p.hasEffect(MobEffects.DOLPHINS_GRACE))
                .canSprint(this.canSprint())
                .leatherBoots(p.getItemBySlot(EquipmentSlot.FEET).is(Items.LEATHER_BOOTS))
                .flying(p.getAbilities().flying)
                .body(p.getDimensions(Pose.STANDING).width(), p.getDimensions(Pose.STANDING).height(),
                        p.getDimensions(Pose.CROUCHING).width(), p.getDimensions(Pose.CROUCHING).height(),
                        p.getDimensions(Pose.SWIMMING).width(), p.getDimensions(Pose.SWIMMING).height())
                .build();
    }

    private double baseMoveSpeed()
    {
        double speed = this.player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        if (this.player.isSprinting())
        {

            speed /= 1.3D;
        }

        return speed;
    }

    private boolean canSprint()
    {
        final Player p = this.player;
        final boolean enoughFood = p.getFoodData().getFoodLevel() > 6 || p.getAbilities().mayfly;
        return enoughFood && !p.hasEffect(MobEffects.BLINDNESS) && !p.isUsingItem() && !p.isFallFlying();
    }

    @Override
    public MoveState step(MoveState state, MoveInput input)
    {
        return MoveEngine.step(this.world, this.profile(), state, input);
    }

    @Override
    public boolean isLoaded(MoveState state)
    {
        return this.world.isLoaded((int) Math.floor(state.x()) >> 4, (int) Math.floor(state.z()) >> 4);
    }
}
