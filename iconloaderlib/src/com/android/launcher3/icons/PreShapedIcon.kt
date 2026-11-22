/*
 * SPDX-FileCopyrightText: The Yasvara Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.launcher3.icons

/**
 * Yasvara: marks an icon that is already drawn in its final shape, such as one from an icon pack
 * [BaseIconFactory] draws it as it is: it is not wrapped into an adaptive icon,
 * so the launcher's shape and the legacy background never apply to it.
 */
interface PreShapedIcon
