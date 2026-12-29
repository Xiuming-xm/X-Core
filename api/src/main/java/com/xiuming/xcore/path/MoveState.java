package com.xiuming.xcore.path;

public final class MoveState
{
    private final double x;
    private final double y;
    private final double z;
    private final double vx;
    private final double vy;
    private final double vz;
    private final float yaw;
    private final float pitch;
    private final boolean onGround;
    private final boolean horizontalCollision;
    private final boolean horizontalCollisionMinor;
    private final boolean sprinting;
    private final boolean crouching;
    private final boolean swimming;
    private final boolean inWater;
    private final boolean inLava;
    private final boolean underwater;
    private final boolean onClimbable;
    private final boolean shiftDown;
    private final boolean flying;
    private final int noJumpDelay;
    private final float fallDistance;
    private final float landingFallDistance;
    private final double stuckX;
    private final double stuckY;
    private final double stuckZ;

    MoveState(Builder b)
    {
        this.x = b.x;
        this.y = b.y;
        this.z = b.z;
        this.vx = b.vx;
        this.vy = b.vy;
        this.vz = b.vz;
        this.yaw = b.yaw;
        this.pitch = b.pitch;
        this.onGround = b.onGround;
        this.horizontalCollision = b.horizontalCollision;
        this.horizontalCollisionMinor = b.horizontalCollisionMinor;
        this.sprinting = b.sprinting;
        this.crouching = b.crouching;
        this.swimming = b.swimming;
        this.inWater = b.inWater;
        this.inLava = b.inLava;
        this.underwater = b.underwater;
        this.onClimbable = b.onClimbable;
        this.shiftDown = b.shiftDown;
        this.flying = b.flying;
        this.noJumpDelay = b.noJumpDelay;
        this.fallDistance = b.fallDistance;
        this.landingFallDistance = b.landingFallDistance;
        this.stuckX = b.stuckX;
        this.stuckY = b.stuckY;
        this.stuckZ = b.stuckZ;
    }

    public static Builder builder()
    {
        return new Builder();
    }

    public Builder toBuilder()
    {
        final Builder b = new Builder();
        b.x = this.x;
        b.y = this.y;
        b.z = this.z;
        b.vx = this.vx;
        b.vy = this.vy;
        b.vz = this.vz;
        b.yaw = this.yaw;
        b.pitch = this.pitch;
        b.onGround = this.onGround;
        b.horizontalCollision = this.horizontalCollision;
        b.horizontalCollisionMinor = this.horizontalCollisionMinor;
        b.sprinting = this.sprinting;
        b.crouching = this.crouching;
        b.swimming = this.swimming;
        b.inWater = this.inWater;
        b.inLava = this.inLava;
        b.underwater = this.underwater;
        b.onClimbable = this.onClimbable;
        b.shiftDown = this.shiftDown;
        b.flying = this.flying;
        b.noJumpDelay = this.noJumpDelay;
        b.fallDistance = this.fallDistance;
        b.landingFallDistance = this.landingFallDistance;
        b.stuckX = this.stuckX;
        b.stuckY = this.stuckY;
        b.stuckZ = this.stuckZ;
        return b;
    }

    public double x() { return this.x; }
    public double y() { return this.y; }
    public double z() { return this.z; }
    public double vx() { return this.vx; }
    public double vy() { return this.vy; }
    public double vz() { return this.vz; }
    public float yaw() { return this.yaw; }
    public float pitch() { return this.pitch; }
    public boolean onGround() { return this.onGround; }
    public boolean horizontalCollision() { return this.horizontalCollision; }
    public boolean horizontalCollisionMinor() { return this.horizontalCollisionMinor; }
    public boolean sprinting() { return this.sprinting; }
    public boolean crouching() { return this.crouching; }
    public boolean swimming() { return this.swimming; }
    public boolean inWater() { return this.inWater; }
    public boolean inLava() { return this.inLava; }
    public boolean underwater() { return this.underwater; }
    public boolean onClimbable() { return this.onClimbable; }
    public boolean shiftDown() { return this.shiftDown; }
    public boolean flying() { return this.flying; }
    public int noJumpDelay() { return this.noJumpDelay; }
    public float fallDistance() { return this.fallDistance; }

    public float landingFallDistance() { return this.landingFallDistance; }
    public double stuckX() { return this.stuckX; }
    public double stuckY() { return this.stuckY; }
    public double stuckZ() { return this.stuckZ; }

    public double height()
    {
        return this.crouching ? 1.5D : (this.swimming ? 0.6D : 1.8D);
    }

    @Override
    public String toString()
    {
        return "MoveState[" + String.format("%.3f,%.3f,%.3f", Double.valueOf(this.x), Double.valueOf(this.y), Double.valueOf(this.z))
                + " v=" + String.format("%.3f,%.3f,%.3f", Double.valueOf(this.vx), Double.valueOf(this.vy), Double.valueOf(this.vz))
                + " ground=" + this.onGround + " yaw=" + this.yaw + "]";
    }

    public static final class Builder
    {
        private double x;
        private double y;
        private double z;
        private double vx;
        private double vy;
        private double vz;
        private float yaw;
        private float pitch;
        private boolean onGround;
        private boolean horizontalCollision;
        private boolean horizontalCollisionMinor;
        private boolean sprinting;
        private boolean crouching;
        private boolean swimming;
        private boolean inWater;
        private boolean inLava;
        private boolean underwater;
        private boolean onClimbable;
        private boolean shiftDown;
        private boolean flying;
        private int noJumpDelay;
        private float fallDistance;
        private float landingFallDistance;
        private double stuckX = 0.0D;
        private double stuckY = 0.0D;
        private double stuckZ = 0.0D;

        public Builder pos(double x, double y, double z) { this.x = x; this.y = y; this.z = z; return this; }
        public Builder velocity(double vx, double vy, double vz) { this.vx = vx; this.vy = vy; this.vz = vz; return this; }
        public Builder x(double x) { this.x = x; return this; }
        public Builder y(double y) { this.y = y; return this; }
        public Builder z(double z) { this.z = z; return this; }
        public Builder vx(double vx) { this.vx = vx; return this; }
        public Builder vy(double vy) { this.vy = vy; return this; }
        public Builder vz(double vz) { this.vz = vz; return this; }
        public Builder yaw(float yaw) { this.yaw = yaw; return this; }
        public Builder pitch(float pitch) { this.pitch = pitch; return this; }
        public Builder onGround(boolean onGround) { this.onGround = onGround; return this; }
        public Builder horizontalCollision(boolean horizontalCollision) { this.horizontalCollision = horizontalCollision; return this; }
        public Builder horizontalCollisionMinor(boolean value) { this.horizontalCollisionMinor = value; return this; }
        public Builder sprinting(boolean sprinting) { this.sprinting = sprinting; return this; }
        public Builder crouching(boolean crouching) { this.crouching = crouching; return this; }
        public Builder swimming(boolean swimming) { this.swimming = swimming; return this; }
        public Builder inWater(boolean inWater) { this.inWater = inWater; return this; }
        public Builder inLava(boolean inLava) { this.inLava = inLava; return this; }
        public Builder underwater(boolean underwater) { this.underwater = underwater; return this; }
        public Builder onClimbable(boolean onClimbable) { this.onClimbable = onClimbable; return this; }
        public Builder shiftDown(boolean shiftDown) { this.shiftDown = shiftDown; return this; }
        public Builder flying(boolean flying) { this.flying = flying; return this; }
        public Builder noJumpDelay(int noJumpDelay) { this.noJumpDelay = noJumpDelay; return this; }
        public Builder fallDistance(float fallDistance) { this.fallDistance = fallDistance; return this; }
        public Builder landingFallDistance(float value) { this.landingFallDistance = value; return this; }
        public Builder stuckSpeedMultiplier(double x, double y, double z) { this.stuckX = x; this.stuckY = y; this.stuckZ = z; return this; }

        public MoveState build()
        {
            return new MoveState(this);
        }
    }
}
