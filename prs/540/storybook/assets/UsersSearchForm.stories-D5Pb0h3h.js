import{a as e,n as t}from"./rolldown-runtime-DkW27tQK.js";import{t as n}from"./react-B6tGW3fj.js";import{t as r}from"./jsx-runtime-ATHzeHXA.js";import{n as i,t as a}from"./UsersSearchForm-ilTpaQlX.js";var o,s,c,l,u,d;function f(){return(f=t((()=>{o=e(n()),i(),s=r(),c={title:`components/Users/UsersSearchForm`,component:a},l=()=>{let[e,t]=(0,o.useState)(`id`),[n,r]=(0,o.useState)(`ASC`),[i,c]=(0,o.useState)(20),[l,u]=(0,o.useState)(``);return(0,s.jsxs)(s.Fragment,{children:[(0,s.jsx)(a,{sortField:e,updateSortField:t,sortDirection:n,updateSortDirection:r,pageSize:i,updatePageSize:c,updateSearch:u}),(0,s.jsxs)(`p`,{children:[`Would ask for: sortField=`,e,`, sortDirection=`,n,`, pageSize=`,i,`, searchString="`,l,`"`]})]})},u=l.bind({}),d=[`Default`],u.parameters={...u.parameters,docs:{...u.parameters?.docs,source:{originalSource:`() => {
  const [sortField, setSortField] = useState("id");
  const [sortDirection, setSortDirection] = useState("ASC");
  const [pageSize, setPageSize] = useState(20);
  const [search, setSearch] = useState("");
  return <>
      <UsersSearchForm sortField={sortField} updateSortField={setSortField} sortDirection={sortDirection} updateSortDirection={setSortDirection} pageSize={pageSize} updatePageSize={setPageSize} updateSearch={setSearch} />
      <p>
        Would ask for: sortField={sortField}, sortDirection={sortDirection},
        pageSize={pageSize}, searchString=&quot;{search}&quot;
      </p>
    </>;
}`,...u.parameters?.docs?.source}}}})))()}f();export{u as Default,d as __namedExportsOrder,c as default};