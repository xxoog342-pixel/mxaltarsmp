package net.altarsmp.legendaries.roles;

public enum PlayerRole {
   TEMP_VAMPIRE,
   TRUE_VAMPIRE,
   TEMP_PALE,
   TRUE_PALE,
   HUMAN,
   TRUE_HUMAN;

   public boolean isVampire() {
      return this == TEMP_VAMPIRE || this == TRUE_VAMPIRE;
   }

   public boolean isPale() {
      return this == TEMP_PALE || this == TRUE_PALE;
   }

   public boolean isTemporary() {
      return this == TEMP_VAMPIRE || this == TEMP_PALE || this == HUMAN;
   }

   public boolean isHuman() {
      return this == HUMAN || this == TRUE_HUMAN;
   }

   public boolean isTrue() {
      return this == TRUE_VAMPIRE || this == TRUE_PALE || this == TRUE_HUMAN;
   }

   // $FF: synthetic method
   private static PlayerRole[] $values() {
      return new PlayerRole[]{TEMP_VAMPIRE, TRUE_VAMPIRE, TEMP_PALE, TRUE_PALE, HUMAN, TRUE_HUMAN};
   }
}
