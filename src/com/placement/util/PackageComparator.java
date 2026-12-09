package com.placement.util;

import com.placement.model.Drive;
import java.util.Comparator;

/** Sorts drives by packageOffered, highest CTC first (ties broken by id so a TreeSet keeps every drive). */
public class PackageComparator implements Comparator<Drive> {
    @Override
    public int compare(Drive a, Drive b) {
        int c = Double.compare(b.getPackageOffered(), a.getPackageOffered());
        return c != 0 ? c : Integer.compare(a.getDriveId(), b.getDriveId());
    }
}