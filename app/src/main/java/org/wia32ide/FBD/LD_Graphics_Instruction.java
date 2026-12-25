// SPDX-License-Identifier: AGPL-3.0-only
package org.wia32ide.FBD;
import java.awt.Graphics;
import java.awt.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

import org.wia32ide.GraphicsLib.FigureType;
import org.wia32ide.GraphicsLib.Figures;
import org.wia32ide.GraphicsLib.StrokeParam;
import org.wia32ide.Windows.TabPaint;


/**
 * 3o|||sheet IDE
 * Ladder diagram layout - lane model (BaranYr method), single pass.
 *
 * ===========================================================================
 * 0. NOTATION
 * ===========================================================================
 *   tau    = 40     offset between the logical y of an element and its wire
 *                   (the wire of an element runs at y + tau)
 *   W_BND  = 20     width of the BND node
 *   w(e), h(e)      width and height of element e
 *
 * Lane (one branch: the main one or a parallel one):
 *   L = < y, H, last >
 *   y     ordinate of the lane (fixed when the lane is created)
 *   H     height of the lane = max( h(e) of its plain elements,
 *                                   H(B) of blocks nested in it )
 *   last  last flow node of the lane (anchor: BST / NXB node, then the last
 *         element, or the BND node of a nested block that ended the lane)
 *
 * Frame (one open block, pushed by BST):
 *   F = < ox, oy, X, lanes >
 *   ox, oy   branching point = position of the BST node (never changes)
 *   X        right edge of everything placed in F
 *   lanes    stack of lanes, lanes[0] = main lane, top = current lane
 *
 * Height of a block:   H(F) = sum of H(L), L in F.lanes
 *
 * State:  sigma = ( x, y, Ymax, Xmax, S, lastfbd ),  S = stack of frames,
 *         top(S) is the current frame, Ltop = top(top(S).lanes).
 *
 * Remark: there are NO floating frame ordinates and NO compensating shifts.
 * The height of a nested block is propagated to its host lane by
 * H(host) <- max(H(host), H(B)); the next parallel branch of the host frame
 * is then placed at  y = L.y + L.H  of the lane it follows.
 *
 * ===========================================================================
 * 1. TRANSITION RULES  (only changed components are listed)
 * ===========================================================================
 * SRG:  x <- 40;  y <- Ymax
 *
 * BST:  pos(e) = (x, y);  x <- x + w(BST)
 *       push F = < ox = pos.x, oy = pos.y, X = x,
 *                  lanes = [ < y = oy, H = 0, last = e > ] >
 *
 * FBD (plain element):  pos(e) = (x, y);  x <- x + w(e)
 *       if S != empty:  F = top(S), L = Ltop
 *            F.X    <- max(F.X, x)
 *            L.H    <- max(L.H, h(e))
 *            L.last <- e
 *       Ymax <- max(Ymax, y + h(e) + tau)
 *       Xmax <- max(Xmax, x + w(e))          (x is already advanced:
 *                                             one element width of margin)
 *       lastfbd <- e
 *
 * NXB:  F = top(S), P = Ltop (the lane that is being closed)
 *       x <- F.ox
 *       y <- P.y + P.H
 *       pos(e) = (x, y);  x <- x + w(NXB)
 *       F.X <- max(F.X, x)
 *       push < y, 0, e > onto F.lanes
 *
 * BND:  F <- pop(S)
 *       x <- F.X;  y <- F.oy;  pos(e) = (x, y);  R = x + W_BND
 *       connect the end of last(L) to R at wire level y(last(L)) + tau
 *             for every lane L of F;  the vertical at R spans the wires
 *             of the main lane and of the last lane
 *       x <- R
 *       if S != empty:  G = top(S), H0 = Ltop(G)
 *            H0.H    <- max(H0.H, H(F))            (height of F goes to its host)
 *            H0.last <- e                          (the BND node continues the lane)
 *            G.X     <- max(G.X, x)
 *       lastfbd <- e
 *
 * ERG:  store ( e, x, y, lastfbd ) in ERGFBD.
 * Vertical():  right rail at x = Xmax; every rung is joined to it from
 *              the end of its lastfbd.
 *
 * ===========================================================================
 * 2. CLOSED FORMS
 * ===========================================================================
 * Block with lanes b_0 (main), b_1 .. b_m, branching point (ox, oy):
 *   y(b_0) = oy
 *   y(b_k) = oy + sum_{j<k} H(b_j)                    (Y-tiling, k >= 1)
 *   x of the first element of b_0 = ox + w(BST)
 *   x of the first element of b_k = ox + w(NXB)       (k >= 1)
 *   X_F    = max( ox + w(BST) + W_0,  max_{k>=1} ( ox + w(NXB) + W_k ) ),
 *            where W_k is the total width of what stands in b_k
 *            (plain elements and nested blocks, a nested block of width
 *            ox' - X' + W_BND counted from its own branching point)
 *   pos(BND) = ( X_F, oy ),   R = X_F + W_BND
 *   H(B)   = sum_k H(b_k),    H(b) = max( max h(e), max H(B') )
 * Rung:  y of the next rung = Ymax (SRG).
 *
 * ===========================================================================
 * 3. PROPERTIES
 * ===========================================================================
 *   1. X-monotonicity: x grows except for NXB (x <- ox), which starts a
 *      lane at the left edge of its block; BND stands at X_F.
 *   2. Y-tiling: lanes of one block do not overlap: y(b_{k+1}) = y(b_k)+H(b_k).
 *   3. Nesting at any depth and in ANY lane (main or parallel): the host lane
 *      gets H(host) >= H(B'), so the next lane of the host frame starts below
 *      the nested block.
 *   4. One rule for all depths: no special case for |S| = 1.
 *   5. Single pass; O(1) per instruction, O(number of lanes) per BND,
 *      O(n) in total.
 *
 * Grammar:   block = BST seq { NXB seq } BND
 *            seq   = { element | block }
 * 
 * 
 * 
 * // Lean

import Std

namespace LD

/-! =========================================================
    1. CONSTANTS
========================================================= -/

def TAU : Nat := 40
def W_BND : Nat := 20
def ROW_MIN : Nat := 70

/-! =========================================================
    2. INSTRUCTIONS
========================================================= -/

inductive Instr where
  | SRG
  | BST (w : Nat)
  | FBD (w h : Nat)
  | NXB (w : Nat)
  | BND
  | ERG
  deriving Repr, DecidableEq

/-! =========================================================
    3. GEOMETRY
========================================================= -/

structure Lane where
  y : Nat
  H : Nat := ROW_MIN
  deriving Repr, DecidableEq

structure Frame where
  ox : Nat
  oy : Nat
  X : Nat
  lanes : List Lane
  deriving Repr

def Frame.height (f : Frame) : Nat :=
  f.lanes.foldl (fun acc l => acc + l.H) 0

/-! =========================================================
    4. Y-TILING INVARIANT

    Lanes are stored newest first.
========================================================= -/

def ValidLanes : List Lane → Prop
  | [] => True
  | [_] => True
  | a :: b :: rest =>
      a.y = b.y + b.H ∧ ValidLanes (b :: rest)

/-! =========================================================
    5. FRAME INVARIANTS
========================================================= -/

def ValidFrame (f : Frame) : Prop :=
  ValidLanes f.lanes

def ValidFrames (frames : List Frame) : Prop :=
  ∀ f ∈ frames, ValidFrame f

/-! =========================================================
    6. UPDATE CURRENT LANE HEIGHT
========================================================= -/

def setHeadHeight (lanes : List Lane) (h : Nat) :
    List Lane :=
  match lanes with
  | [] => []
  | l :: ls =>
      { l with H := max l.H h } :: ls

theorem valid_setHeadHeight
    (lanes : List Lane)
    (hv : ValidLanes lanes)
    (h : Nat) :
    ValidLanes (setHeadHeight lanes h) := by
  cases lanes with
  | nil =>
      simp [setHeadHeight, ValidLanes]
  | cons l ls =>
      cases ls with
      | nil =>
          simp [setHeadHeight, ValidLanes]
      | cons p rest =>
          simpa [setHeadHeight, ValidLanes] using hv

/-! =========================================================
    7. ADD PARALLEL LANE
========================================================= -/

def addLane (lanes : List Lane) : List Lane :=
  match lanes with
  | [] => []
  | p :: _ =>
      { y := p.y + p.H, H := ROW_MIN } :: lanes

theorem valid_addLane
    (lanes : List Lane)
    (hv : ValidLanes lanes) :
    ValidLanes (addLane lanes) := by
  cases lanes with
  | nil =>
      simp [addLane, ValidLanes]
  | cons p rest =>
      change
        (p.y + p.H = p.y + p.H) ∧
        ValidLanes (p :: rest)
      exact ⟨rfl, hv⟩

/-! =========================================================
    8. PROPAGATE NESTED BLOCK HEIGHT
========================================================= -/

def propagateHeight
    (lanes : List Lane)
    (blockHeight : Nat) : List Lane :=
  setHeadHeight lanes blockHeight

theorem valid_propagateHeight
    (lanes : List Lane)
    (hv : ValidLanes lanes)
    (blockHeight : Nat) :
    ValidLanes (propagateHeight lanes blockHeight) := by
  exact valid_setHeadHeight lanes hv blockHeight

/-! =========================================================
    9. OPEN FRAME (BST)
========================================================= -/

def openFrame (x y w : Nat) : Frame :=
  {
    ox := x
    oy := y
    X := x + w
    lanes := [{ y := y, H := ROW_MIN }]
  }

theorem openFrame_valid
    (x y w : Nat) :
    ValidFrame (openFrame x y w) := by
  simp [ValidFrame, openFrame, ValidLanes]

/-! =========================================================
    10. NEXT BRANCH (NXB)
========================================================= -/

def nextBranch (f : Frame) (w : Nat) : Frame :=
  match f.lanes with
  | [] => f
  | _ :: _ =>
      {
        f with
        X := max f.X (f.ox + w)
        lanes := addLane f.lanes
      }

theorem nextBranch_valid
    (f : Frame)
    (hv : ValidFrame f)
    (w : Nat) :
    ValidFrame (nextBranch f w) := by
  unfold ValidFrame at hv ⊢
  cases hlanes : f.lanes with
  | nil =>
      simp [nextBranch, hlanes, ValidLanes]
  | cons p rest =>
      have hp : ValidLanes (p :: rest) := by
        simpa [hlanes] using hv
      simpa [nextBranch, hlanes] using
        (valid_addLane (p :: rest) hp)

/-! =========================================================
    11. GROW FRAME
========================================================= -/

def growFrame (f : Frame) (h : Nat) : Frame :=
  {
    f with
    lanes := propagateHeight f.lanes h
  }

theorem growFrame_valid
    (f : Frame)
    (hv : ValidFrame f)
    (h : Nat) :
    ValidFrame (growFrame f h) := by
  unfold ValidFrame at hv ⊢
  exact valid_propagateHeight f.lanes hv h

/-! =========================================================
    12. WIDTH PROPAGATION
========================================================= -/

def extendRight (f : Frame) (right : Nat) : Frame :=
  {
    f with
    X := max f.X right
  }

theorem extendRight_covers
    (f : Frame)
    (right : Nat) :
    (extendRight f right).X ≥ right := by
  simp [extendRight]
  exact Nat.le_max_right f.X right

/-! =========================================================
    13. BLOCK CLOSING (BND)
========================================================= -/

def blockRight (f : Frame) : Nat :=
  f.X + W_BND

theorem blockRight_ge_content
    (f : Frame) :
    blockRight f ≥ f.X := by
  unfold blockRight
  exact Nat.le_add_right f.X W_BND

/-! =========================================================
    14. MINIMUM LANE HEIGHT
========================================================= -/

def LaneHeightOK (l : Lane) : Prop :=
  l.H ≥ ROW_MIN

theorem initialLane_heightOK
    (y : Nat) :
    LaneHeightOK ({ y := y, H := ROW_MIN }) := by
  simp [LaneHeightOK, ROW_MIN]

/-! =========================================================
    15. FRAME HEIGHT
========================================================= -/

theorem frame_height_nonnegative
    (f : Frame) :
    f.height ≥ 0 := by
  exact Nat.zero_le _

end LD

 */

public class LD_Graphics_Instruction {

    static final int TAU     = 40;
    static final int W_BND   = 20;
    static final int ROW_MIN = 70;
    Graphics graphics;

    public Stack<Frame>    bst    = new Stack<>();
    public List<FBX_Pos>   ERGFBD = new ArrayList<>();
    public Stack<FBD>      strng  = new Stack<>();

public int x = 20;
public int y = 40;
public int rngcount = 0;
public int Ymax = 40;
public int Xmax = 800;
public FBD lastfbd;



    public LD_Graphics_Instruction(Graphics graphics, TabPaint pane)
    {
        this.graphics = graphics;
    }





    public void SRG(FBD item)
    {
        x = 40;
        y = Ymax;
        item.x = 0;
        item.y = Ymax + 30;
        item.setWidth(40);
        item.setHeight(20);
        Gighlighting.rungcountdraw(graphics, rngcount, item.y);
        strng.push(item);
        lastfbd = item;

    }

public void INF(FBD item) {
    item.x = 50;
    item.y = y;

    int fontsize = 12; 
     String inf = "NULL";
     String colorn ="#333333";
    if (item.instruction != null && item.instruction.operands != null && !item.instruction.operands.isEmpty()) {
        String fntsz = item.instruction.operands.get(0);
        if (fntsz != null) {
            try {
                fontsize = Integer.parseInt(fntsz.trim()); 
                colorn = "#" + item.instruction.operands.get(1);
                inf = item.instruction.operands.get(2);
                inf = inf.substring(1, inf.length() - 1);
            } catch (NumberFormatException e) {

            }
        }
    }

    


    Figures fgrs = new Figures(
        item.ld_unit,
        FigureType.TEXT,
        new Point(50, item.y + 15),
        colorn,
        inf,
        new StrokeParam(fontsize)
    );

    item.setWidth(fgrs.Draw(graphics, 0, 0));
    item.setHeight(fontsize + 15);
    y = item.y + item.getHeight();

    if (Ymax < y) {
        Ymax = y;
    }
    if (Xmax < (x + item.getWidth())) {
        Xmax = x + item.getWidth() + 20;
    }

}

public void ERG(FBD item)
{
   // item.y = y;
  //  item.setWidth(40);
    FBX_Pos fbxpos = new FBX_Pos(item, x, y);
    fbxpos.LastItem = lastfbd;
    ERGFBD.add(fbxpos);

    Ymax = Math.max(Ymax, y + ROW_MIN);
    item.ServiceData=rngcount;
    rngcount++;

}


    public void NOP(FBD item)
    {
        item.y = y;
        item.setWidth(40);
        x += item.getWidth();
    }



    public void BST(FBD item)
    {
        item.x = x;
        item.y = y;
        x += item.getWidth();

        bst.push(new Frame(item, x));

        new Figures(null,FigureType.LINE, new Point(item.x, item.y + TAU), new Point(item.x + item.getWidth(), item.y + TAU), "#a0a0a0", null, new StrokeParam(1)).Draw(graphics, 0, 0);
    }


public void NXB(FBD item)
{
    Frame f = bst.peek();
    Lane  p = f.top(); 

    x = f.ox;
    y = p.y + p.H; 

    item.x = x;
    item.y = y;
    x += item.getWidth();

    f.X = Math.max(f.X, x);
    f.lanes.push(new Lane(item, y));
    Ymax = Math.max(Ymax, y + ROW_MIN);

    Gighlighting.DrawNXB(graphics, item.x, item.y, f.fbd.y, item.getWidth());
    Gighlighting.Linex(item.x,item.x+20,item.y,graphics);
}



    public void BND(FBD item)
    {
        item.setWidth(W_BND);

        Frame f = bst.pop();
        x = f.X;
        y = f.oy;
   
   

        item.x = x;
        item.y = y;
        int R = item.x + item.getWidth();

        Lane main = f.lanes.get(0);
        Lane tail = f.top();
        int mainEnd = main.last.x + main.last.getWidth();

        // connectors of the lanes between the main one and the tail lane
        for (int i = 1; i < f.lanes.size() - 1; i++)
        {
            FBD l = f.lanes.get(i).last;
            new Figures(null,FigureType.LINE, new Point(l.x + l.getWidth(), l.y + TAU), new Point(R, l.y + TAU), "#a0a0a0", null, new StrokeParam(1)).Draw(graphics, 0, 0);
        }

        // main wire, vertical at R and the tail lane
        Gighlighting.DrawBND(graphics, mainEnd, item.y, R, tail.last.getWidth(), tail.last.x, tail.last.y);
        Gighlighting.Linex(item.x,item.x+20,item.y,graphics);

        x = R;

        // the block becomes a part of its host lane
        if (!bst.empty())
        {
            Frame g    = bst.peek();
            Lane  host = g.top();
            host.H     = Math.max(host.H, f.height());
            host.last  = item;
            g.X        = Math.max(g.X, x);
        }

        lastfbd = item;
    }


    public void FBD_isNULL(FBD item)
    {
        item.x = x;
        item.y = y;
        item.setWidth(20);
        item.setHeight(50);
    }


    public void FBD(FBD item)
    {
        item.x = x;
        item.y = y;

        item.Draw(graphics, x, y);


        x += item.getWidth();

        if (!bst.empty())
        {
            Frame f = bst.peek();
            Lane  l = f.top();
            f.X    = Math.max(f.X, x);
            l.H    = Math.max(l.H, item.getHeight());
            l.last = item;
        }

        Ymax = Math.max(Ymax, y + item.getHeight() + TAU);
        if (Xmax < (x + item.getWidth())) { Xmax = x + item.getWidth(); }

        lastfbd = item;


    }


    public void Vertical()
    {

        Gighlighting.VerticalScheme(Xmax, Ymax, graphics);

        for (FBX_Pos itm : ERGFBD)
        {
            if (itm.LastItem == null) {               

                 continue; 
            
            }
            itm.fbd.x = Xmax;
            itm.fbd.y = itm.y+30;
            itm.fbd.setWidth(100);
            itm.fbd.setHeight(20);

            Gighlighting.DrawEnd(graphics, Xmax, itm.x, itm.y, itm.LastItem.x, itm.fbd.x, itm.LastItem.getWidth(), itm.LastItem.y,itm.fbd.ServiceData);
        }
    }


    /** One branch of a block: ordinate, height and last node. */
    public static class Lane
    {
        public final int y;
        public int  H = ROW_MIN;
        public FBD  last;

        Lane(FBD anchor, int y)
        {
            this.y = y;
            this.last = anchor;
        }
    }


    /** One open block (pushed by BST). */
    public static class Frame
    {
        public final FBD fbd;            // BST node
        public final int ox, oy;         // branching point (fixed)
        public int X;                    // right edge of the content
        public final Stack<Lane> lanes = new Stack<>();

        Frame(FBD bstNode, int xAfterBst)
        {
            this.fbd = bstNode;
            this.ox  = bstNode.x;
            this.oy  = bstNode.y;
            this.X   = xAfterBst;
            lanes.push(new Lane(bstNode, oy));
        }

        Lane top() { return lanes.peek(); }

        int height()
        {
            int h = 0;
            for (Lane l : lanes) { h += l.H; }
            return h;
        }
    }


    /** End-of-rung record. */
    public class FBX_Pos
    {
        public FBD fbd;
        public FBD LastItem;
        int x, y;

        public FBX_Pos(FBD fbd, int x, int y)
        {
            this.fbd = fbd;
            this.x = x;
            this.y = y;
        }
    }

}