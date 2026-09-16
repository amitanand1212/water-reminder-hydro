import React, { useState } from 'react';
import {
  View,
  Text,
  StyleSheet,
  ScrollView,
  TextInput,
  TouchableOpacity,
  KeyboardAvoidingView,
  Platform,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { router } from 'expo-router';
import { GradientBackground } from '../../components/ui/GradientBackground';
import { Button } from '../../components/ui/Button';
import { Card } from '../../components/ui/Card';
import { WeightPicker } from '../../components/onboarding/WeightPicker';
import { useHydrationStore } from '../../store/hydrationStore';
import { goalFromWeightKg, lbToKg, kgToLb, mlToLitres } from '../../utils/calculations';
import { Colors } from '../../constants/colors';
import { Spacing, BorderRadius } from '../../constants/spacing';
import { fs, MAX_CONTENT_WIDTH } from '../../utils/responsive';

const GOAL_STEP_ML = 100;
const MIN_GOAL_ML = 500;
const MAX_GOAL_ML = 6000;

export default function EditProfileModal() {
  const insets = useSafeAreaInsets();
  const user = useHydrationStore((s) => s.user);
  const saveUser = useHydrationStore((s) => s.saveUser);

  const [name, setName] = useState(user?.name ?? '');
  const [unit, setUnit] = useState<'kg' | 'lb'>(user?.weightUnit ?? 'kg');
  const [weight, setWeight] = useState(() => {
    const kg = user?.weightKg ?? 70;
    return user?.weightUnit === 'lb' ? Math.round(kgToLb(kg)) : Math.round(kg);
  });
  const [goalMl, setGoalMl] = useState(user?.dailyGoalMl ?? goalFromWeightKg(70));
  // Once the goal is nudged by hand, stop recalculating it from weight.
  const [goalOverridden, setGoalOverridden] = useState(false);

  const weightKg = unit === 'kg' ? weight : lbToKg(weight);
  const recommendedMl = goalFromWeightKg(weightKg);

  const applyWeight = (next: number) => {
    setWeight(next);
    if (!goalOverridden) {
      const kg = unit === 'kg' ? next : lbToKg(next);
      setGoalMl(goalFromWeightKg(kg));
    }
  };

  const switchUnit = (next: 'kg' | 'lb') => {
    if (next === unit) return;
    // Convert the current value so the displayed weight means the same thing.
    const converted =
      next === 'lb' ? Math.round(kgToLb(weightKg)) : Math.round(weightKg);
    setUnit(next);
    setWeight(converted);
  };

  const nudgeGoal = (delta: number) => {
    setGoalOverridden(true);
    setGoalMl((prev) => Math.min(MAX_GOAL_ML, Math.max(MIN_GOAL_ML, prev + delta)));
  };

  const resetGoal = () => {
    setGoalOverridden(false);
    setGoalMl(recommendedMl);
  };

  const canSave = name.trim().length >= 2;

  const handleSave = () => {
    if (!canSave) return;
    saveUser({
      name: name.trim(),
      weightKg,
      weightUnit: unit,
      dailyGoalMl: goalMl,
    });
    router.back();
  };

  return (
    <GradientBackground colors={[Colors.background, '#EBF5FF']}>
      <KeyboardAvoidingView
        behavior={Platform.OS === 'ios' ? 'padding' : undefined}
        style={styles.flex}
      >
        <ScrollView
          contentContainerStyle={[
            styles.content,
            { paddingTop: insets.top + Spacing.md, paddingBottom: insets.bottom + Spacing.xl },
          ]}
          showsVerticalScrollIndicator={false}
          keyboardShouldPersistTaps="handled"
        >
          <View style={styles.header}>
            <TouchableOpacity onPress={() => router.back()} hitSlop={12}>
              <Text style={styles.cancel}>Cancel</Text>
            </TouchableOpacity>
            <Text style={styles.headerTitle}>Edit Profile</Text>
            {/* Spacer keeps the title optically centred */}
            <View style={styles.headerSpacer} />
          </View>

          <Text style={styles.sectionLabel}>Your Name</Text>
          <View style={[styles.inputContainer, name.length > 0 && styles.inputFocused]}>
            <Text style={styles.inputIcon}>👤</Text>
            <TextInput
              value={name}
              onChangeText={setName}
              placeholder="Enter your name"
              placeholderTextColor={Colors.textTertiary}
              style={styles.input}
              autoCapitalize="words"
              returnKeyType="done"
            />
          </View>

          <Text style={styles.sectionLabel}>Weight</Text>
          <View style={styles.toggle}>
            {(['kg', 'lb'] as const).map((u) => (
              <TouchableOpacity
                key={u}
                style={[styles.toggleBtn, unit === u && styles.toggleActive]}
                onPress={() => switchUnit(u)}
              >
                <Text style={[styles.toggleText, unit === u && styles.toggleTextActive]}>
                  {u.toUpperCase()}
                </Text>
              </TouchableOpacity>
            ))}
          </View>
          {/* Remount on unit change — the picker positions itself via the
              ScrollView's initial contentOffset, which does not re-apply. */}
          <WeightPicker key={unit} value={weight} onChange={applyWeight} unit={unit} />

          <Text style={styles.sectionLabel}>Daily Goal</Text>
          <Card style={styles.goalCard} padding={16}>
            <View style={styles.stepperRow}>
              <TouchableOpacity
                style={[styles.stepBtn, goalMl <= MIN_GOAL_ML && styles.stepBtnDisabled]}
                onPress={() => nudgeGoal(-GOAL_STEP_ML)}
                disabled={goalMl <= MIN_GOAL_ML}
              >
                <Text style={styles.stepBtnText}>−</Text>
              </TouchableOpacity>

              <View style={styles.goalValueWrap}>
                <Text style={styles.goalValue}>{mlToLitres(goalMl)}L</Text>
                <Text style={styles.goalMl}>{goalMl} ml</Text>
              </View>

              <TouchableOpacity
                style={[styles.stepBtn, goalMl >= MAX_GOAL_ML && styles.stepBtnDisabled]}
                onPress={() => nudgeGoal(GOAL_STEP_ML)}
                disabled={goalMl >= MAX_GOAL_ML}
              >
                <Text style={styles.stepBtnText}>+</Text>
              </TouchableOpacity>
            </View>

            <Text style={styles.goalHint}>
              Recommended for {unit === 'kg' ? `${weight} kg` : `${weight} lb`}:{' '}
              {mlToLitres(recommendedMl)}L
            </Text>

            {goalMl !== recommendedMl && (
              <TouchableOpacity onPress={resetGoal} hitSlop={8}>
                <Text style={styles.resetLink}>Use recommended goal</Text>
              </TouchableOpacity>
            )}
          </Card>

          <Card style={styles.infoCard} padding={12} shadow="none">
            <Text style={styles.infoText}>
              💙 Changing your goal updates today's progress too. Your history, streak and badges
              stay exactly as they are.
            </Text>
          </Card>

          <Button label="Save Changes" onPress={handleSave} disabled={!canSave} style={styles.cta} />
        </ScrollView>
      </KeyboardAvoidingView>
    </GradientBackground>
  );
}

const styles = StyleSheet.create({
  flex: { flex: 1 },
  content: {
    width: '100%',
    maxWidth: MAX_CONTENT_WIDTH,
    alignSelf: 'center',
    flexGrow: 1,
    paddingHorizontal: Spacing.lg,
    gap: Spacing.sm,
  },
  header: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginBottom: Spacing.sm,
  },
  cancel: { fontSize: fs(16), color: Colors.primary, fontWeight: '600' },
  headerTitle: { fontSize: fs(18), fontWeight: '800', color: Colors.textPrimary },
  headerSpacer: { width: 56 },
  sectionLabel: {
    fontSize: fs(12),
    fontWeight: '700',
    color: Colors.textSecondary,
    textTransform: 'uppercase',
    letterSpacing: 1,
    marginTop: Spacing.sm,
    marginLeft: 4,
  },
  inputContainer: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: Colors.surface,
    borderRadius: BorderRadius.xl,
    borderWidth: 2,
    borderColor: Colors.border,
    paddingHorizontal: 16,
    paddingVertical: 14,
    gap: 10,
  },
  inputFocused: { borderColor: Colors.primary },
  inputIcon: { fontSize: fs(18) },
  input: {
    flex: 1,
    fontSize: fs(16),
    color: Colors.textPrimary,
    fontWeight: '500',
  },
  toggle: {
    flexDirection: 'row',
    backgroundColor: Colors.border,
    borderRadius: BorderRadius.pill,
    padding: 4,
    gap: 4,
    alignSelf: 'center',
  },
  toggleBtn: {
    paddingVertical: 8,
    paddingHorizontal: 24,
    borderRadius: BorderRadius.pill,
  },
  toggleActive: { backgroundColor: Colors.primary },
  toggleText: { fontSize: fs(14), fontWeight: '600', color: Colors.textSecondary },
  toggleTextActive: { color: '#fff' },
  goalCard: { gap: 10 },
  stepperRow: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
  },
  stepBtn: {
    width: 48,
    height: 48,
    borderRadius: 24,
    backgroundColor: `${Colors.primary}15`,
    alignItems: 'center',
    justifyContent: 'center',
  },
  stepBtnDisabled: { opacity: 0.4 },
  stepBtnText: { fontSize: fs(24), fontWeight: '700', color: Colors.primary, marginTop: -2 },
  goalValueWrap: { alignItems: 'center' },
  goalValue: { fontSize: fs(28), fontWeight: '800', color: Colors.primary },
  goalMl: { fontSize: fs(12), color: Colors.textSecondary },
  goalHint: { fontSize: fs(12), color: Colors.textSecondary, textAlign: 'center' },
  resetLink: {
    fontSize: fs(13),
    color: Colors.primary,
    fontWeight: '600',
    textAlign: 'center',
  },
  infoCard: {
    backgroundColor: `${Colors.primary}12`,
    borderWidth: 1,
    borderColor: `${Colors.primary}22`,
    marginTop: Spacing.sm,
  },
  infoText: { fontSize: fs(13), color: Colors.primaryDark, lineHeight: fs(20) },
  cta: { marginTop: Spacing.md },
});
