package org.cloudbus.cloudsim.examples.evaluation;

/*
 * Task 5 - generates the two required charts from the CSV files written by
 * PolicyEvaluation. Uses only the JDK (BufferedImage/ImageIO).
 */

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

public class Task5ChartGenerator {

	private static final String RUNS_CSV = "results/task5-runs.csv";
	private static final String HOST_CSV = "results/task5-host-cpu.csv";
	private static final String ENERGY_CHART = "charts/task5-energy-comparison.png";
	private static final String CPU_CHART = "charts/task5-host-cpu-distribution.png";

	private static final String[] POLICIES = { "first", "best", "worst" };
	private static final Color[] COLORS = {
			new Color(65, 105, 225), new Color(46, 139, 87), new Color(219, 112, 42) };

	public static void main(String[] args) throws IOException {
		new File("charts").mkdirs();

		double[][] energy = readEnergy(RUNS_CSV);
		double[][] cpuByHost = readHostCpu(HOST_CSV);

		drawEnergyChart(energy);
		drawHostCpuChart(cpuByHost);
		System.out.println("Charts written: " + ENERGY_CHART + ", " + CPU_CHART);
	}

	/** [policy][seed] energy in Joules. */
	private static double[][] readEnergy(String path) throws IOException {
		double[][] values = new double[POLICIES.length][5];
		BufferedReader reader = new BufferedReader(new FileReader(path));
		reader.readLine();
		String line;
		int[] count = new int[POLICIES.length];
		while ((line = reader.readLine()) != null) {
			String[] f = line.split(",");
			int p = index(f[0]);
			if (p >= 0 && count[p] < 5) {
				values[p][count[p]++] = Double.parseDouble(f[9]);
			}
		}
		reader.close();
		return values;
	}

	/** [policy][host] mean CPU utilisation (%) across the five seeds. */
	private static double[][] readHostCpu(String path) throws IOException {
		double[][] sums = new double[POLICIES.length][10];
		int[][] counts = new int[POLICIES.length][10];
		BufferedReader reader = new BufferedReader(new FileReader(path));
		reader.readLine();
		String line;
		while ((line = reader.readLine()) != null) {
			String[] f = line.split(",");
			int p = index(f[0]);
			int host = Integer.parseInt(f[2]);
			if (p >= 0 && host >= 0 && host < 10) {
				sums[p][host] += Double.parseDouble(f[3]);
				counts[p][host]++;
			}
		}
		reader.close();
		double[][] result = new double[POLICIES.length][10];
		for (int p = 0; p < POLICIES.length; p++) {
			for (int h = 0; h < 10; h++) {
				result[p][h] = counts[p][h] == 0 ? 0 : sums[p][h] / counts[p][h];
			}
		}
		return result;
	}

	private static int index(String policy) {
		for (int i = 0; i < POLICIES.length; i++) {
			if (POLICIES[i].equals(policy)) {
				return i;
			}
		}
		return -1;
	}

	private static double mean(double[] values) {
		double sum = 0;
		for (double v : values) {
			sum += v;
		}
		return sum / values.length;
	}

	private static double std(double[] values) {
		double m = mean(values);
		double sum = 0;
		for (double v : values) {
			sum += (v - m) * (v - m);
		}
		return Math.sqrt(sum / values.length);
	}

	private static void drawEnergyChart(double[][] energy) throws IOException {
		int w = 900, h = 600;
		BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = setup(image);
		int left = 95, right = 40, top = 80, bottom = 85;
		int plotW = w - left - right, plotH = h - top - bottom;

		double[] means = new double[3];
		double[] deviations = new double[3];
		double max = 0;
		for (int p = 0; p < 3; p++) {
			means[p] = mean(energy[p]);
			deviations[p] = std(energy[p]);
			max = Math.max(max, means[p] + deviations[p]);
		}
		double yMax = max * 1.15;

		drawFrame(g, left, top, plotW, plotH, yMax, "Energy (J)");
		drawTitle(g, "Average Energy Consumption by Placement Policy", w);
		drawSubtitle(g, "Mean of 5 seeds; error bars = standard deviation", w);

		double slot = plotW / 3.0;
		for (int p = 0; p < 3; p++) {
			double barW = slot * 0.5;
			double x = left + slot * p + (slot - barW) / 2;
			double barH = means[p] / yMax * plotH;
			double y = top + plotH - barH;
			g.setColor(COLORS[p]);
			g.fillRect((int) x, (int) y, (int) barW, (int) barH);
			g.setColor(Color.BLACK);
			g.drawRect((int) x, (int) y, (int) barW, (int) barH);

			// error bar
			double err = deviations[p] / yMax * plotH;
			double cx = x + barW / 2;
			g.setStroke(new BasicStroke(2f));
			g.drawLine((int) cx, (int) (y - err), (int) cx, (int) (y + err));
			g.drawLine((int) (cx - 8), (int) (y - err), (int) (cx + 8), (int) (y - err));
			g.drawLine((int) (cx - 8), (int) (y + err), (int) (cx + 8), (int) (y + err));
			g.setStroke(new BasicStroke(1f));

			g.setFont(new Font("SansSerif", Font.PLAIN, 13));
			String label = String.format("%.0f J", means[p]);
			g.drawString(label, (int) (cx - g.getFontMetrics().stringWidth(label) / 2), (int) (y - err - 8));
			String name = POLICIES[p].substring(0, 1).toUpperCase() + POLICIES[p].substring(1) + "-Fit";
			g.setFont(new Font("SansSerif", Font.BOLD, 14));
			g.drawString(name, (int) (cx - g.getFontMetrics().stringWidth(name) / 2), top + plotH + 25);
		}

		g.setColor(Color.DARK_GRAY);
		g.setFont(new Font("SansSerif", Font.PLAIN, 13));
		g.drawString("Placement policy", w / 2 - 50, h - 20);
		ImageIO.write(image, "png", new File(ENERGY_CHART));
	}

	private static void drawHostCpuChart(double[][] cpu) throws IOException {
		int w = 950, h = 600;
		BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = setup(image);
		int left = 95, right = 40, top = 90, bottom = 85;
		int plotW = w - left - right, plotH = h - top - bottom;

		double max = 0;
		for (int p = 0; p < 3; p++) {
			for (int host = 0; host < 10; host++) {
				max = Math.max(max, cpu[p][host]);
			}
		}
		double yMax = Math.max(10, max * 1.15);

		drawFrame(g, left, top, plotW, plotH, yMax, "CPU utilisation (%)");
		drawTitle(g, "Average CPU Utilisation per Host by Placement Policy", w);
		drawSubtitle(g, "Mean across 5 seeds; inactive hosts contribute 0%", w);

		double groupW = plotW / 10.0;
		double barW = groupW / 3.6;
		for (int host = 0; host < 10; host++) {
			double groupX = left + groupW * host + (groupW - 3 * barW - 2 * 2) / 2;
			for (int p = 0; p < 3; p++) {
				double x = groupX + p * (barW + 2);
				double barH = cpu[p][host] / yMax * plotH;
				double y = top + plotH - barH;
				g.setColor(COLORS[p]);
				g.fillRect((int) x, (int) y, (int) barW, (int) barH);
				g.setColor(Color.BLACK);
				g.drawRect((int) x, (int) y, (int) barW, (int) barH);
			}
			g.setColor(Color.DARK_GRAY);
			g.setFont(new Font("SansSerif", Font.PLAIN, 12));
			String label = "H" + host;
			g.drawString(label, (int) (groupX + (3 * barW + 4) / 2 - g.getFontMetrics().stringWidth(label) / 2),
					top + plotH + 22);
		}

		// legend
		int legendX = left + 20, legendY = top + 15;
		for (int p = 0; p < 3; p++) {
			g.setColor(COLORS[p]);
			g.fillRect(legendX, legendY + p * 22 - 10, 16, 14);
			g.setColor(Color.BLACK);
			g.drawRect(legendX, legendY + p * 22 - 10, 16, 14);
			g.setFont(new Font("SansSerif", Font.PLAIN, 12));
			String name = POLICIES[p].substring(0, 1).toUpperCase() + POLICIES[p].substring(1) + "-Fit";
			g.drawString(name, legendX + 22, legendY + p * 22);
		}

		g.setColor(Color.DARK_GRAY);
		g.setFont(new Font("SansSerif", Font.PLAIN, 13));
		g.drawString("Host ID", w / 2 - 30, h - 20);
		ImageIO.write(image, "png", new File(CPU_CHART));
	}

	private static Graphics2D setup(BufferedImage image) {
		Graphics2D g = image.createGraphics();
		g.setColor(Color.WHITE);
		g.fillRect(0, 0, image.getWidth(), image.getHeight());
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(Color.BLACK);
		return g;
	}

	private static void drawTitle(Graphics2D g, String title, int width) {
		g.setColor(Color.BLACK);
		g.setFont(new Font("SansSerif", Font.BOLD, 20));
		g.drawString(title, (width - g.getFontMetrics().stringWidth(title)) / 2, 38);
	}

	private static void drawSubtitle(Graphics2D g, String subtitle, int width) {
		g.setColor(Color.DARK_GRAY);
		g.setFont(new Font("SansSerif", Font.PLAIN, 13));
		g.drawString(subtitle, (width - g.getFontMetrics().stringWidth(subtitle)) / 2, 60);
	}

	private static void drawFrame(Graphics2D g, int left, int top, int plotW, int plotH,
			double yMax, String yLabel) {
		g.setColor(Color.BLACK);
		g.drawRect(left, top, plotW, plotH);
		g.setFont(new Font("SansSerif", Font.PLAIN, 12));
		for (int i = 0; i <= 5; i++) {
			int y = top + plotH - (int) (plotH * i / 5.0);
			g.drawLine(left - 5, y, left, y);
			String tick = String.format("%.0f", yMax * i / 5.0);
			g.drawString(tick, left - 8 - g.getFontMetrics().stringWidth(tick), y + 4);
			if (i > 0) {
				g.setColor(new Color(230, 230, 230));
				g.drawLine(left + 1, y, left + plotW - 1, y);
				g.setColor(Color.BLACK);
			}
		}
		g.setFont(new Font("SansSerif", Font.BOLD, 13));
		int textWidth = g.getFontMetrics().stringWidth(yLabel);
		double centerY = top + plotH / 2.0;
		g.rotate(-Math.PI / 2);
		g.drawString(yLabel, (int) -(centerY + textWidth / 2.0), 20);
		g.rotate(Math.PI / 2);
	}
}
