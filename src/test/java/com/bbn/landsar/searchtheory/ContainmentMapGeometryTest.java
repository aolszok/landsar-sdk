package com.bbn.landsar.searchtheory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import org.junit.Test;

import com.bbn.landsar.geospatial.BoundingBox;
import com.bbn.landsar.motionmodel.ProbabilityDistribution;
import com.metsci.glimpse.util.geo.LatLonGeo;

/**
 * Grid geometry of {@link ContainmentMap} implementations: cell size, binning and cell bounds must agree, otherwise
 * search placement and POD (computed from cell indices) end up away from where the probability is.
 */
public class ContainmentMapGeometryTest {

	// ~20 x 20 km box in southern Poland (50 x 49 cells of ~400 m)
	private static final BoundingBox BOX = new BoundingBox(50.27064671223355, 50.09083305272283, 18.70038370402177, 18.419586617633506);

	@Test
	public void probabilityDistributionCellIsOneCellNotTheWholeBox() {
		ProbabilityDistribution pd = new ProbabilityDistribution(UUID.randomUUID(), 0L, new double[1][1], BOX);
		assertEquals(50, pd.getNumLat());
		assertEquals(49, pd.getNumLon());
		double nsBoxKm = (BOX.getNorthLatDeg() - BOX.getSouthLatDeg()) * ContainmentMap.DEG_2_KM;
		assertEquals(nsBoxKm / pd.getNumLat(), pd.getNSCellExtentKm(), 1e-9);
		assertEquals(0.4, pd.getNSCellExtentKm(), 0.01);
		assertEquals(0.4, pd.getEWCellExtentKm(), 0.02);
	}

	@Test
	public void cellsTileTheBoxFromTheNorthWestCorner() {
		ProbabilityDistribution pd = new ProbabilityDistribution(UUID.randomUUID(), 0L, new double[1][1], BOX);
		BoundingBox nw = pd.calculateCellForIndices(0, 0);
		assertEquals(BOX.getNorthLatDeg(), nw.getNorthLatDeg(), 1e-12);
		assertEquals(BOX.getWestLonDeg(), nw.getWestLonDeg(), 1e-12);
		BoundingBox se = pd.calculateCellForIndices(pd.getNumLat() - 1, pd.getNumLon() - 1);
		assertEquals(BOX.getSouthLatDeg(), se.getSouthLatDeg(), 1e-9);
		assertEquals(BOX.getEastLonDeg(), se.getEastLonDeg(), 1e-9);
		// neighbours share edges
		BoundingBox next = pd.calculateCellForIndices(1, 1);
		assertEquals(nw.getSouthLatDeg(), next.getNorthLatDeg(), 1e-12);
		assertEquals(nw.getEastLonDeg(), next.getWestLonDeg(), 1e-12);
	}

	@Test
	public void everyBinnedPointLiesInsideItsCell() {
		Random rnd = new Random(3);
		List<LatLonGeo> pts = new ArrayList<>();
		for (int k = 0; k < 2000; k++) {
			pts.add(LatLonGeo.fromDeg(BOX.getSouthLatDeg() + rnd.nextDouble() * (BOX.getNorthLatDeg() - BOX.getSouthLatDeg()),
					BOX.getWestLonDeg() + rnd.nextDouble() * (BOX.getEastLonDeg() - BOX.getWestLonDeg())));
		}
		int[] dims = ContainmentMap.determineNumLonAndNumLat(BOX);
		ContainmentMappingInternalRep rep = new ContainmentMappingInternalRep(BOX, dims[0], dims[1], pts,
				Collections.nCopies(pts.size(), 1.0 / pts.size()));
		ProbabilityDistribution pd = new ProbabilityDistribution(UUID.randomUUID(), 0L, rep.getCellProbs(), BOX);
		for (ContainmentMap map : new ContainmentMap[] {rep, pd}) {
			assertEquals(rep.getNSCellExtentKm(), map.getNSCellExtentKm(), 1e-12);
			assertEquals(rep.getEWCellExtentKm(), map.getEWCellExtentKm(), 1e-12);
			for (LatLonGeo p : pts) {
				int i = ContainmentMap.latIndexFor(BOX, map.getNumLat(), p.getLatDeg());
				int j = ContainmentMap.lonIndexFor(BOX, map.getNumLon(), p.getLonDeg());
				assertTrue("cell [" + i + "][" + j + "] holds probability of its point", map.getCellProbs()[i][j] > 0);
				BoundingBox cell = map.calculateCellForIndices(i, j);
				assertTrue(p + " inside " + cell, p.getLatDeg() <= cell.getNorthLatDeg() + 1e-12 && p.getLatDeg() >= cell.getSouthLatDeg() - 1e-12
						&& p.getLonDeg() >= cell.getWestLonDeg() - 1e-12 && p.getLonDeg() <= cell.getEastLonDeg() + 1e-12);
			}
		}
	}

	@Test
	public void indicesAreClampedToTheGrid() {
		assertEquals(0, ContainmentMap.latIndexFor(BOX, 50, BOX.getNorthLatDeg() + 1));
		assertEquals(49, ContainmentMap.latIndexFor(BOX, 50, BOX.getSouthLatDeg() - 1));
		assertEquals(49, ContainmentMap.latIndexFor(BOX, 50, BOX.getSouthLatDeg()));
		assertEquals(0, ContainmentMap.lonIndexFor(BOX, 49, BOX.getWestLonDeg() - 1));
		assertEquals(48, ContainmentMap.lonIndexFor(BOX, 49, BOX.getEastLonDeg()));
	}
}
