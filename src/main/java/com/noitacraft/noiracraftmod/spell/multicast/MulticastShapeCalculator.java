package com.noitacraft.noiracraftmod.spell.multicast;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.world.phys.Vec3;

/**
 * Computes firing directions for multicast shapes using player-relative axes.
 *
 * Coordinate system (player-relative):
 *   Forward = look direction
 *   Right   = forward × worldUp
 *   Up      = right × forward
 *
 * Direction filling priority: forward first, then smallest angle to forward,
 * ties broken by up-then-left. Unfilled direction slots remain empty.
 */
public class MulticastShapeCalculator {
    private static final Random RANDOM = new Random();

    /**
     * Calculate firing directions for the given shape.
     *
     * @param shape    the multicast shape type
     * @param count    number of directions to generate (used by CIRCLE, SCATTER, BURST)
     * @param baseLook player's look direction (forward axis)
     * @param spread   spread angle in degrees (used by SCATTER)
     * @return ordered list of direction vectors, highest-priority first
     */
    public static List<Vec3> calculateShapeDirections(ShapeType shape, int count,
                                                       Vec3 baseLook, float spread) {
        Vec3 forward = baseLook;
        Vec3 worldUp = new Vec3(0, 1, 0);
        Vec3 rawRight = forward.cross(worldUp);
        if (rawRight.lengthSqr() < 1e-8) {
            rawRight = new Vec3(1, 0, 0);
        }
        final Vec3 right = rawRight.normalize();
        Vec3 playerUp = right.cross(forward).normalize();

        List<Vec3> directions = new ArrayList<>();

        switch (shape) {
            case I_SHAPE -> {
                directions.add(forward);
                directions.add(forward.reverse());
            }
            case Y_SHAPE -> {
                double angle = Math.toRadians(45);
                directions.add(rotateAroundAxis(forward, playerUp, -angle));
                directions.add(rotateAroundAxis(forward, playerUp, +angle));
            }
            case T_SHAPE -> {
                double halfPi = Math.PI / 2;
                directions.add(forward);
                directions.add(rotateAroundAxis(forward, playerUp, -halfPi));
                directions.add(rotateAroundAxis(forward, playerUp, +halfPi));
            }
            case W_SHAPE -> {
                double angle = Math.toRadians(30);
                directions.add(forward);
                directions.add(rotateAroundAxis(forward, right, +angle));
                directions.add(rotateAroundAxis(forward, right, -angle));
            }
            case CIRCLE -> {
                for (int i = 0; i < count; i++) {
                    double theta = 2 * Math.PI * RANDOM.nextDouble();
                    double phi = Math.acos(2 * RANDOM.nextDouble() - 1);
                    directions.add(new Vec3(
                        Math.cos(theta) * Math.sin(phi),
                        Math.cos(phi),
                        Math.sin(theta) * Math.sin(phi)
                    ));
                }
            }
            case PENTAGRAM -> {
                double step = 2 * Math.PI / 5;
                List<Vec3> pentaDirs = new ArrayList<>();
                for (int i = 0; i < 5; i++) {
                    pentaDirs.add(rotateAroundAxis(forward, playerUp, i * step));
                }
                pentaDirs.sort((a, b) -> {
                    double angleA = Math.acos(Math.abs(a.dot(forward)));
                    double angleB = Math.acos(Math.abs(b.dot(forward)));
                    int cmp = Double.compare(angleA, angleB);
                    if (cmp != 0) return cmp;
                    cmp = Double.compare(b.y, a.y);
                    if (cmp != 0) return cmp;
                    double leftA = -a.dot(right);
                    double leftB = -b.dot(right);
                    return Double.compare(leftB, leftA);
                });
                directions.addAll(pentaDirs);
            }
            case SCATTER -> {
                float spreadRad = (float) Math.toRadians(spread);
                for (int i = 0; i < count; i++) {
                    float randomYaw = (RANDOM.nextFloat() - 0.5f) * spreadRad;
                    float randomPitch = (RANDOM.nextFloat() - 0.5f) * spreadRad * 0.5f;
                    Vec3 dir = rotateAroundAxis(forward, playerUp, randomYaw);
                    dir = rotateAroundAxis(dir, right, randomPitch);
                    directions.add(dir);
                }
            }
            default -> {
                // BURST or NONE: all in same direction
                for (int i = 0; i < count; i++) {
                    directions.add(forward);
                }
            }
        }

        return directions;
    }

    /**
     * Rotate vector v around axis k by angle (radians) using Rodrigues' rotation formula.
     */
    public static Vec3 rotateAroundAxis(Vec3 v, Vec3 axis, double angle) {
        if (axis.lengthSqr() < 1e-8) return v;
        axis = axis.normalize();
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double dot = v.dot(axis);
        double k = 1.0 - cos;
        double cx = axis.y * v.z - axis.z * v.y;
        double cy = axis.z * v.x - axis.x * v.z;
        double cz = axis.x * v.y - axis.y * v.x;
        return new Vec3(
            v.x * cos + cx * sin + axis.x * dot * k,
            v.y * cos + cy * sin + axis.y * dot * k,
            v.z * cos + cz * sin + axis.z * dot * k
        );
    }
}
