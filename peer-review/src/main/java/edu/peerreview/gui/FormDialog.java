package edu.peerreview.gui;

import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;

/** 通用表单对话框：标签在上、输入通栏（Vercel / Spectrum 表单规范）。支持单行 / 口令 / 多行 / 复选。 */
final class FormDialog extends JDialog {

    /** 字段描述。 */
    record Field(String label, String initial, boolean password, boolean area, boolean check, boolean checked) {
        static Field text(String label, String initial) { return new Field(label, initial, false, false, false, false); }
        static Field password(String label) { return new Field(label, "", true, false, false, false); }
        static Field area(String label, String initial) { return new Field(label, initial, false, true, false, false); }
        static Field check(String label, boolean checked) { return new Field(label, "", false, false, true, checked); }
    }

    private final List<JComponent> inputs = new ArrayList<>();
    private boolean ok = false;

    private FormDialog(Component parent, String title, List<Field> fields) {
        super(JOptionPane.getFrameForComponent(parent), title, true);
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Ui.SURFACE);
        root.setBorder(javax.swing.BorderFactory.createEmptyBorder(Ui.S6, Ui.S6, Ui.S4, Ui.S6));

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Ui.SURFACE);
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1;
        g.gridx = 0;
        g.insets = new Insets(0, 0, 0, 0);
        g.gridy = 0;
        form.add(Ui.h1(title), g);

        for (Field f : fields) {
            g.gridy++;
            g.insets = new Insets(Ui.S4, 0, Ui.S1, 0);
            form.add(Ui.fieldLabel(f.label()), g);
            g.gridy++;
            g.insets = new Insets(0, 0, 0, 0);
            JComponent input;
            if (f.check()) {
                JCheckBox cb = new JCheckBox();
                cb.setSelected(f.checked());
                cb.setBackground(Ui.SURFACE);
                input = cb;
            } else if (f.area()) {
                JTextArea ta = new JTextArea(6, 36);
                ta.setLineWrap(true);
                ta.setWrapStyleWord(true);
                ta.setText(f.initial());
                ta.setFont(Ui.font(14f, java.awt.Font.PLAIN));
                input = new JScrollPane(ta);
            } else if (f.password()) {
                input = new JPasswordField(24);
            } else {
                JTextField tf = new JTextField(f.initial(), 24);
                input = tf;
            }
            inputs.add(input);
            form.add(input, g);
        }

        JPanel buttons = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, Ui.S2, 0));
        buttons.setBackground(Ui.SURFACE);
        buttons.setBorder(javax.swing.BorderFactory.createEmptyBorder(Ui.S4, 0, 0, 0));
        javax.swing.JButton okBtn = Ui.primary("确定", null);
        javax.swing.JButton cancel = Ui.button("取消", null);
        okBtn.addActionListener(e -> { ok = true; dispose(); });
        cancel.addActionListener(e -> dispose());
        buttons.add(cancel);
        buttons.add(okBtn);

        root.add(Ui.scroll(form), BorderLayout.CENTER);
        root.add(buttons, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().setDefaultButton(okBtn);
        setPreferredSize(new Dimension(520, Math.min(760, 160 + fields.size() * 92)));
        pack();
        setLocationRelativeTo(parent);
    }

    /** 显示并返回各字段值（复选框返回 "true"/"false"）；取消返回 null。 */
    static String[] show(Component parent, String title, List<Field> fields) {
        FormDialog d = new FormDialog(parent, title, fields);
        d.setVisible(true);
        if (!d.ok) return null;
        String[] out = new String[fields.size()];
        for (int i = 0; i < fields.size(); i++) {
            JComponent c = d.inputs.get(i);
            if (c instanceof JCheckBox cb) out[i] = String.valueOf(cb.isSelected());
            else if (c instanceof JScrollPane sp) out[i] = ((JTextArea) sp.getViewport().getView()).getText();
            else if (c instanceof JPasswordField pf) out[i] = new String(pf.getPassword());
            else out[i] = ((JTextField) c).getText();
        }
        return out;
    }
}
