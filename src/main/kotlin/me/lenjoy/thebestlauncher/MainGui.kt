package me.lenjoy.thebestlauncher

import java.awt.BorderLayout
import java.awt.Font
import javax.swing.BoxLayout
import javax.swing.DropMode
import javax.swing.JButton
import javax.swing.JComboBox
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JList
import javax.swing.JPanel
import javax.swing.JTextArea

fun main() {
	val frame = JFrame("The Best Launcher")
	frame.defaultCloseOperation = JFrame.EXIT_ON_CLOSE

	val panel = JPanel()
	val layout = BoxLayout(panel, BoxLayout.Y_AXIS)
	panel.layout = layout
	panel.alignmentY

	val button = JButton("Start").apply { panel.add(this) }

	frame.add(panel)
	frame.setSize(800, 500)
	frame.isVisible = true
}