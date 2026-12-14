import{a as e,n as t}from"./rolldown-runtime-DkW27tQK.js";import{t as n}from"./react-B6tGW3fj.js";import{t as r}from"./jsx-runtime-ATHzeHXA.js";import{n as i,t as a}from"./ManageCowsModal-CXK5Vct1.js";var o,s,c,l,u,d,f;function p(){return(p=t((()=>{o=e(n()),i(),s=r(),c={title:`components/Game/ManageCowsModal`,component:a},l=e=>{let[t,n]=o.useState(!0),r=(t,r)=>{console.log(`Buy ${r} cows for farmer:`,t),e.onBuy(t,r),n(!1)},i=(t,r)=>{console.log(`Sell ${r} cows for farmer:`,t),e.onSell(t,r),n(!1)};return(0,s.jsx)(a,{...e,isOpen:t,onClose:()=>n(!1),onBuy:r,onSell:i})},u=l.bind({}),u.args={number:1,message:`buy`,farmer:{username:`testuser`,gameId:1}},d=l.bind({}),d.args={number:1,message:`sell`,farmer:{username:`testuser`,gameId:1}},f=[`BuyCows`,`SellCows`],u.parameters={...u.parameters,docs:{...u.parameters?.docs,source:{originalSource:`args => {
  const [isOpen, setIsOpen] = React.useState(true);
  const onBuy = (farmer, num) => {
    console.log(\`Buy \${num} cows for farmer:\`, farmer);
    args.onBuy(farmer, num);
    setIsOpen(false);
  };
  const onSell = (farmer, num) => {
    console.log(\`Sell \${num} cows for farmer:\`, farmer);
    args.onSell(farmer, num);
    setIsOpen(false);
  };
  return <ManageCowsModal {...args} isOpen={isOpen} onClose={() => setIsOpen(false)} onBuy={onBuy} onSell={onSell} />;
}`,...u.parameters?.docs?.source}}},d.parameters={...d.parameters,docs:{...d.parameters?.docs,source:{originalSource:`args => {
  const [isOpen, setIsOpen] = React.useState(true);
  const onBuy = (farmer, num) => {
    console.log(\`Buy \${num} cows for farmer:\`, farmer);
    args.onBuy(farmer, num);
    setIsOpen(false);
  };
  const onSell = (farmer, num) => {
    console.log(\`Sell \${num} cows for farmer:\`, farmer);
    args.onSell(farmer, num);
    setIsOpen(false);
  };
  return <ManageCowsModal {...args} isOpen={isOpen} onClose={() => setIsOpen(false)} onBuy={onBuy} onSell={onSell} />;
}`,...d.parameters?.docs?.source}}}})))()}p();export{u as BuyCows,d as SellCows,f as __namedExportsOrder,c as default};