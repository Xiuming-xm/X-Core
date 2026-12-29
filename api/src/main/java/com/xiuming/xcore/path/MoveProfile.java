package com.xiuming.xcore.path;

public final class MoveProfile
{
    private final double moveSpeed;
    private final double jumpStrength;
    private final double jumpBoost;
    private final double gravity;
    private final double stepHeight;
    private final double airAcceleration;
    private final double sprintAirAcceleration;
    private final double sneakingInputScale;
    private final double depthStriderLevel;
    private final double waterEfficiency;
    private final boolean waterEfficiencyFraction;
    private final boolean candidateStepHeights;
    private final boolean jumpKeepsVelocity;
    private final boolean horizontalZeroTogether;
    private final boolean slowFalling;
    private final int levitationAmplifier;
    private final boolean dolphinsGrace;
    private final boolean canSprint;
    private final boolean leatherBoots;
    private final boolean flying;
    private final double standingWidth;
    private final double standingHeight;
    private final double crouchingWidth;
    private final double crouchingHeight;
    private final double swimmingWidth;
    private final double swimmingHeight;
    private final boolean measured;

    private MoveProfile(Builder b)
    {
        this.moveSpeed = b.moveSpeed;
        this.jumpStrength = b.jumpStrength;
        this.jumpBoost = b.jumpBoost;
        this.gravity = b.gravity;
        this.stepHeight = b.stepHeight;
        this.airAcceleration = b.airAcceleration;
        this.sprintAirAcceleration = b.sprintAirAcceleration;
        this.sneakingInputScale = b.sneakingInputScale;
        this.depthStriderLevel = b.depthStriderLevel;
        this.waterEfficiency = b.waterEfficiency;
        this.waterEfficiencyFraction = b.waterEfficiencyFraction;
        this.candidateStepHeights = b.candidateStepHeights;
        this.jumpKeepsVelocity = b.jumpKeepsVelocity;
        this.horizontalZeroTogether = b.horizontalZeroTogether;
        this.slowFalling = b.slowFalling;
        this.levitationAmplifier = b.levitationAmplifier;
        this.dolphinsGrace = b.dolphinsGrace;
        this.canSprint = b.canSprint;
        this.leatherBoots = b.leatherBoots;
        this.flying = b.flying;
        this.standingWidth = positive(b.standingWidth, 0.6D);
        this.standingHeight = positive(b.standingHeight, 1.8D);
        this.crouchingWidth = positive(b.crouchingWidth, 0.6D);
        this.crouchingHeight = positive(b.crouchingHeight, 1.5D);
        this.swimmingWidth = positive(b.swimmingWidth, 0.6D);
        this.swimmingHeight = positive(b.swimmingHeight, 0.6D);
        this.measured = b.measured;
    }

    public static Builder builder()
    {
        return new Builder();
    }

    public double moveSpeed() { return this.moveSpeed; }

    public double jumpStrength() { return this.jumpStrength; }

    public double jumpBoost() { return this.jumpBoost; }

    public double gravity() { return this.gravity; }

    public double stepHeight() { return this.stepHeight; }

    public double airAcceleration() { return this.airAcceleration; }

    public double sprintAirAcceleration() { return this.sprintAirAcceleration; }

    public double sneakingInputScale() { return this.sneakingInputScale; }

    public double depthStriderLevel() { return this.depthStriderLevel; }

    public double waterEfficiency() { return this.waterEfficiency; }

    public boolean waterEfficiencyFraction() { return this.waterEfficiencyFraction; }

    public boolean candidateStepHeights() { return this.candidateStepHeights; }

    public boolean jumpKeepsVelocity() { return this.jumpKeepsVelocity; }

    public boolean horizontalZeroTogether() { return this.horizontalZeroTogether; }

    public boolean slowFalling() { return this.slowFalling; }

    public int levitationAmplifier() { return this.levitationAmplifier; }

    public boolean dolphinsGrace() { return this.dolphinsGrace; }

    public boolean canSprint() { return this.canSprint; }

    public boolean leatherBoots() { return this.leatherBoots; }

    public boolean flying() { return this.flying; }

    public boolean measured() { return this.measured; }

    public Builder toBuilder()
    {
        return new Builder()
                .moveSpeed(this.moveSpeed).jumpStrength(this.jumpStrength).jumpBoost(this.jumpBoost)
                .gravity(this.gravity).stepHeight(this.stepHeight)
                .airAcceleration(this.airAcceleration).sprintAirAcceleration(this.sprintAirAcceleration)
                .sneakingInputScale(this.sneakingInputScale)
                .depthStriderLevel(this.depthStriderLevel).waterEfficiency(this.waterEfficiency)
                .waterEfficiencyFraction(this.waterEfficiencyFraction)
                .candidateStepHeights(this.candidateStepHeights).jumpKeepsVelocity(this.jumpKeepsVelocity)
                .horizontalZeroTogether(this.horizontalZeroTogether)
                .slowFalling(this.slowFalling).levitationAmplifier(this.levitationAmplifier)
                .dolphinsGrace(this.dolphinsGrace).canSprint(this.canSprint)
                .leatherBoots(this.leatherBoots).flying(this.flying)
                .body(this.standingWidth, this.standingHeight, this.crouchingWidth, this.crouchingHeight,
                        this.swimmingWidth, this.swimmingHeight)
                .measured(this.measured);
    }

    public double width(boolean crouching, boolean swimming)
    {
        return swimming ? this.swimmingWidth : (crouching ? this.crouchingWidth : this.standingWidth);
    }

    public double height(boolean crouching, boolean swimming)
    {
        return swimming ? this.swimmingHeight : (crouching ? this.crouchingHeight : this.standingHeight);
    }

    private static double positive(double value, double fallback)
    {
        return value > 1.0E-6D && !Double.isNaN(value) && !Double.isInfinite(value) ? value : fallback;
    }

    public static final class Builder
    {
        private double moveSpeed = 0.1D;
        private double jumpStrength = 0.42D;
        private double jumpBoost = 0.0D;
        private double gravity = 0.08D;
        private double stepHeight = 0.6D;
        private double airAcceleration = 0.02D;
        private double sprintAirAcceleration = 0.026D;
        private double sneakingInputScale = 0.3D;
        private double depthStriderLevel = 0.0D;
        private double waterEfficiency = 0.0D;
        private boolean waterEfficiencyFraction = false;
        private boolean candidateStepHeights = false;
        private boolean jumpKeepsVelocity = false;
        private boolean horizontalZeroTogether = false;
        private boolean slowFalling = false;
        private int levitationAmplifier = -1;
        private boolean dolphinsGrace = false;
        private boolean canSprint = true;
        private boolean leatherBoots = false;
        private boolean flying = false;
        private double standingWidth = 0.6D;
        private double standingHeight = 1.8D;
        private double crouchingWidth = 0.6D;
        private double crouchingHeight = 1.5D;
        private double swimmingWidth = 0.6D;
        private double swimmingHeight = 0.6D;
        private boolean measured = false;

        public Builder moveSpeed(double value) { this.moveSpeed = value; return this; }
        public Builder jumpStrength(double value) { this.jumpStrength = value; return this; }
        public Builder jumpBoost(double value) { this.jumpBoost = value; return this; }
        public Builder gravity(double value) { this.gravity = value; return this; }
        public Builder stepHeight(double value) { this.stepHeight = value; return this; }
        public Builder airAcceleration(double value) { this.airAcceleration = value; return this; }
        public Builder sprintAirAcceleration(double value) { this.sprintAirAcceleration = value; return this; }
        public Builder sneakingInputScale(double value) { this.sneakingInputScale = value; return this; }
        public Builder depthStriderLevel(double value) { this.depthStriderLevel = value; return this; }
        public Builder waterEfficiency(double value) { this.waterEfficiency = value; return this; }
        public Builder waterEfficiencyFraction(boolean value) { this.waterEfficiencyFraction = value; return this; }
        public Builder candidateStepHeights(boolean value) { this.candidateStepHeights = value; return this; }
        public Builder jumpKeepsVelocity(boolean value) { this.jumpKeepsVelocity = value; return this; }
        public Builder horizontalZeroTogether(boolean value) { this.horizontalZeroTogether = value; return this; }
        public Builder slowFalling(boolean value) { this.slowFalling = value; return this; }
        public Builder levitationAmplifier(int value) { this.levitationAmplifier = value; return this; }
        public Builder dolphinsGrace(boolean value) { this.dolphinsGrace = value; return this; }
        public Builder canSprint(boolean value) { this.canSprint = value; return this; }
        public Builder leatherBoots(boolean value) { this.leatherBoots = value; return this; }
        public Builder flying(boolean value) { this.flying = value; return this; }

        public Builder measured(boolean value) { this.measured = value; return this; }

        public Builder body(double standingWidth, double standingHeight, double crouchingWidth, double crouchingHeight,
                double swimmingWidth, double swimmingHeight)
        {
            this.standingWidth = standingWidth;
            this.standingHeight = standingHeight;
            this.crouchingWidth = crouchingWidth;
            this.crouchingHeight = crouchingHeight;
            this.swimmingWidth = swimmingWidth;
            this.swimmingHeight = swimmingHeight;
            return this;
        }

        public MoveProfile build()
        {
            return new MoveProfile(this);
        }
    }
}
