package it.fantaasta.helper;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.*;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    static final String PREF = "fanta_state";
    final String[] ids = {"P","D","C","A"};
    final String[] names = {"Portieri","Difensori","Centrocampisti","Attaccanti"};
    final int[] slots = {3,8,8,6};
    double[] pct = {8,20,27,45};
    double budget = 500;
    final ArrayList<Purchase> purchases = new ArrayList<>();
    LinearLayout root, allocations, purchasesBox, strategyBox;
    TextView budgetLeft, spentText, slotsLeft, pctTotal;
    SharedPreferences sp;

    static class Purchase {
        String player, role; double price;
        Purchase(String p,String r,double x){player=p;role=r;price=x;}
    }

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        sp=getSharedPreferences(PREF,MODE_PRIVATE);
        load();
        buildUi();
        refresh();
    }

    TextView tv(String text,int size,boolean bold){
        TextView t=new TextView(this); t.setText(text); t.setTextSize(size);
        t.setTextColor(0xFF111827); t.setPadding(4,4,4,4);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    LinearLayout box(){
        LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(14,14,14,14); l.setBackgroundColor(0xFFFFFFFF);
        return l;
    }
    EditText input(String hint, int type){
        EditText e=new EditText(this); e.setHint(hint); e.setSingleLine(true);
        e.setInputType(type); e.setPadding(12,8,12,8); return e;
    }
    Button btn(String s){ Button b=new Button(this); b.setText(s); return b; }

    void buildUi(){
        ScrollView sv=new ScrollView(this);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(14,14,14,30); root.setBackgroundColor(0xFFF3F4F6);
        sv.addView(root); setContentView(sv);

        LinearLayout hero=box(); hero.setBackgroundColor(0xFF111827);
        TextView h=tv("⚽ Fanta Asta Helper",25,true); h.setTextColor(0xFFFFFFFF);
        hero.addView(h); TextView sub=tv("Strategia d'asta aggiornata in tempo reale",14,false); sub.setTextColor(0xFFCBD5E1); hero.addView(sub);
        LinearLayout stats=new LinearLayout(this); stats.setOrientation(LinearLayout.HORIZONTAL);
        budgetLeft=tv("",18,true); spentText=tv("",18,true); slotsLeft=tv("",18,true);
        pctTotal=tv("",18,true);
        stats.addView(stat("Budget residuo",budgetLeft)); stats.addView(stat("Speso",spentText));
        stats.addView(stat("Slot",slotsLeft)); stats.addView(stat("%",pctTotal)); hero.addView(stats); root.addView(hero);

        root.addView(tv("1. Budget e strategia",20,true));
        LinearLayout budgetBox=box();
        EditText budgetIn=input("Budget iniziale",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        budgetIn.setText(String.valueOf((int)budget)); budgetBox.addView(tv("Budget iniziale (Fanta milioni)",12,false)); budgetBox.addView(budgetIn);
        budgetIn.setOnFocusChangeListener((v,has)->{if(!has){Double x=num(((EditText)v).getText().toString());if(x!=null&&x>0){budget=x;save();refresh();}}});
        allocations=new LinearLayout(this); allocations.setOrientation(LinearLayout.VERTICAL); budgetBox.addView(allocations);
        Button normalize=btn("Normalizza percentuali al 100%");
        normalize.setOnClickListener(v->{normalizePct();save();refresh();});
        budgetBox.addView(normalize); root.addView(budgetBox);

        root.addView(tv("2. Registra acquisto",20,true));
        LinearLayout add=box();
        EditText player=input("Nome giocatore",InputType.TYPE_CLASS_TEXT);
        EditText price=input("Prezzo (mln)",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner role=new Spinner(this); ArrayAdapter<String> ad=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,names);role.setAdapter(ad);
        add.addView(player);add.addView(role);add.addView(price);
        Button addBtn=btn("+ Aggiungi acquisto");
        addBtn.setOnClickListener(v->{
            String p=player.getText().toString().trim(); Double x=num(price.getText().toString());
            int ri=role.getSelectedItemPosition();
            if(p.isEmpty()||x==null||x<0){toast("Inserisci giocatore e prezzo");return;}
            if(countRole(ids[ri])>=slots[ri]){toast("Slot del ruolo completati");return;}
            if(x>remaining()+0.0001){toast("Budget residuo insufficiente");return;}
            purchases.add(new Purchase(p,ids[ri],x)); player.setText("");price.setText(""); save();refresh();
        });
        add.addView(addBtn); root.addView(add);

        root.addView(tv("Acquisti",20,true)); purchasesBox=new LinearLayout(this);purchasesBox.setOrientation(LinearLayout.VERTICAL);root.addView(purchasesBox);
        root.addView(tv("3. Strategia residua",20,true)); strategyBox=new LinearLayout(this);strategyBox.setOrientation(LinearLayout.VERTICAL);root.addView(strategyBox);
        Button reset=btn("Azzera asta");
        reset.setOnClickListener(v->{new android.app.AlertDialog.Builder(this).setTitle("Azzera asta?").setMessage("Cancello tutti gli acquisti e ripristino 500 mln?").setNegativeButton("No",null).setPositiveButton("Sì",(d,w)->{budget=500;pct=new double[]{8,20,27,45};purchases.clear();save();refresh();}).show();});
        root.addView(reset);
    }

    View stat(String label,TextView value){
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setPadding(5,5,5,5);
        TextView a=tv(label,10,false);a.setTextColor(0xFFCBD5E1);l.addView(a);l.addView(value);
        l.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));return l;
    }

    void refresh(){
        budgetLeft.setText(fmt(remaining()));spentText.setText(fmt(spent()));slotsLeft.setText(String.valueOf(totalLeft()));
        double sum=0;for(double x:pct)sum+=x;pctTotal.setText(fmt(sum)+"%");
        renderAllocations();renderPurchases();renderStrategy();
    }
    void renderAllocations(){
        allocations.removeAllViews();
        for(int i=0;i<4;i++){
            final int k=i; LinearLayout l=box();
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);
            TextView n=tv(names[i]+" ("+countRole(ids[i])+"/"+slots[i]+")",15,true);row.addView(n,new LinearLayout.LayoutParams(0,-2,1));
            EditText e=input("%",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);e.setText(fmt(pct[i]));
            row.addView(e,new LinearLayout.LayoutParams(90,-2));
            l.addView(row);
            TextView val=tv("Budget teorico: "+fmt(budget*pct[i]/100)+" mln",13,false);l.addView(val);
            e.setOnFocusChangeListener((v,has)->{if(!has){Double x=num(((EditText)v).getText().toString());if(x!=null&&x>=0){pct[k]=x;save();refresh();}}});
            allocations.addView(l);
        }
    }
    void renderPurchases(){
        purchasesBox.removeAllViews();
        for(int i=purchases.size()-1;i>=0;i--){
            final int idx=i;Purchase p=purchases.get(i);
            LinearLayout l=box();TextView t=tv(p.player+" • "+names[index(p.role)]+" • "+fmt(p.price)+" mln",15,true);l.addView(t);
            Button del=btn("Elimina");del.setOnClickListener(v->{purchases.remove(idx);save();refresh();});l.addView(del);purchasesBox.addView(l);
        }
        if(purchases.isEmpty())purchasesBox.addView(tv("Nessun acquisto registrato.",13,false));
    }
    void renderStrategy(){
        strategyBox.removeAllViews(); double rem=remaining(), weight=0;
        for(int i=0;i<4;i++)if(slots[i]-countRole(ids[i])>0)weight+=pct[i];
        for(int i=0;i<4;i++){
            int left=slots[i]-countRole(ids[i]); if(left<=0)continue;
            double roleBudget=weight>0?rem*pct[i]/weight:0, avg=roleBudget/left;
            LinearLayout l=box();l.setBackgroundColor(0xFFEEF2FF);
            l.addView(tv(names[i],16,true));
            l.addView(tv("Budget residuo consigliato: "+fmt(roleBudget)+" mln",14,false));
            l.addView(tv("Media per slot: "+fmt(avg)+" mln",14,true));
            strategyBox.addView(l);
        }
    }
    void normalizePct(){double s=0;for(double x:pct)s+=x;if(s<=0){pct=new double[]{8,20,27,45};return;}for(int i=0;i<4;i++)pct[i]=pct[i]*100/s;}
    int countRole(String r){int n=0;for(Purchase p:purchases)if(p.role.equals(r))n++;return n;}
    int totalLeft(){int n=0;for(int i=0;i<4;i++)n+=slots[i]-countRole(ids[i]);return n;}
    double spent(){double s=0;for(Purchase p:purchases)s+=p.price;return s;}
    double remaining(){return budget-spent();}
    int index(String r){for(int i=0;i<4;i++)if(ids[i].equals(r))return i;return 0;}
    Double num(String s){try{return Double.parseDouble(s.replace(',','.'));}catch(Exception e){return null;}}
    String fmt(double x){return String.format(java.util.Locale.ITALY,"%.1f",x).replace(","," .").replace(" .0",".0");}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    void save(){
        SharedPreferences.Editor e=sp.edit();e.putFloat("budget",(float)budget);
        for(int i=0;i<4;i++)e.putFloat("pct"+i,(float)pct[i]);
        e.putInt("n",purchases.size());
        for(int i=0;i<purchases.size();i++){Purchase p=purchases.get(i);e.putString("p"+i,p.player);e.putString("r"+i,p.role);e.putFloat("x"+i,(float)p.price);}
        e.apply();
    }
    void load(){
        budget=sp.getFloat("budget",500f);for(int i=0;i<4;i++)pct[i]=sp.getFloat("pct"+i,(float)pct[i]);
        int n=sp.getInt("n",0);for(int i=0;i<n;i++)purchases.add(new Purchase(sp.getString("p"+i,""),sp.getString("r"+i,"P"),sp.getFloat("x"+i,0)));
    }
}
