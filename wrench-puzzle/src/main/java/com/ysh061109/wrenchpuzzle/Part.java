package com.ysh061109.wrenchpuzzle;

import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One piece of a finished contraption, placed relative to its middle. */
public record Part(String item, Vector3f offset, Quaternionf rotation, Vector3f scale) {}
